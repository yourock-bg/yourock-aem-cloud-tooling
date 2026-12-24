package com.yourockbg.core.contentpublish;

import org.apache.commons.lang3.StringUtils;
import org.apache.sling.api.SlingHttpServletRequest;
import org.apache.sling.api.SlingHttpServletResponse;
import org.apache.sling.api.servlets.HttpConstants;
import org.apache.sling.api.servlets.SlingAllMethodsServlet;
import org.apache.sling.servlets.annotations.SlingServletPaths;
import org.apache.sling.servlets.annotations.SlingServletResourceTypes;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.servlet.Servlet;
import java.io.IOException;
import java.io.PrintWriter;

import static java.util.Objects.isNull;

/**
 * Sling POST servlet bound to {@value #PATH} that performs tree activation or
 * cache invalidation via {@link TreeActivationService} and streams progress
 * back to the caller as Server-Sent Events ({@code text/event-stream}).
 *
 * <p>Supported request parameters:</p>
 * <ul>
 *   <li>{@code targetPage} (required) — root repository path to process; a leading
 *       {@code /} is prepended if omitted.</li>
 *   <li>{@code action} (required) — {@code "add"} to activate matching resources
 *       using {@link ActivationFilters#from(SlingHttpServletRequest)}, or
 *       {@code "invalidate"} to invalidate activated resources on {@code publish}.</li>
 *   <li>{@code onlyActivated}, {@code ignoreDeactivated}, {@code onlyModified} —
 *       optional boolean filter parameters used when {@code action} is {@code "add"}.</li>
 *   <li>{@code dryRun} — optional boolean parameter; when {@code true}, simulates
 *       the operation and emits SSE events without invoking replication.</li>
 * </ul>
 *
 * <p>Missing {@code targetPage} or an empty {@code action} returns HTTP {@code 400}.
 * Failures during streaming emit a terminal SSE {@code error} event; an
 * {@link InterruptedException} also restores the thread's interrupt status.</p>
 *
 * @author martinknyazyan
 */
@SlingServletResourceTypes(
        resourceTypes = {},
        methods = HttpConstants.METHOD_POST
)
@SlingServletPaths(TreeActivationSseServlet.PATH)
@Component(
        service = Servlet.class,
        immediate = true
)
public class TreeActivationSseServlet extends SlingAllMethodsServlet {
    private static final Logger log = LoggerFactory.getLogger(TreeActivationSseServlet.class);

    /**
     * Endpoint path at which this servlet accepts tree replication POST requests.
     */
    static final String PATH = "/bin/tree/replication";

    @Reference
    private TreeActivationService treeActivationService;

    /**
     * Validates request parameters, configures SSE response headers, executes the
     * requested {@code add} or {@code invalidate} operation, and flushes each SSE
     * {@code event:}/{@code data:} frame to the response writer as it is emitted.
     *
     * @param request  the incoming Sling POST request containing {@code targetPage},
     *                 {@code action}, and optional filter flags
     * @param response the Sling response written as a {@code text/event-stream}
     * @throws IOException if sending an HTTP error or acquiring the response writer fails
     */
    @Override
    protected void doPost(SlingHttpServletRequest request, SlingHttpServletResponse response)
            throws IOException {
        final RequestTarget target = resolveTarget(request);
        if (isNull(target)) {
            response.sendError(SlingHttpServletResponse.SC_BAD_REQUEST, "Expected targetPage parameter");
            return;
        }
        if (StringUtils.isEmpty(target.getAction())) {
            response.sendError(SlingHttpServletResponse.SC_BAD_REQUEST, "Unsupported action: " + target.getAction());
            return;
        }
        final boolean dryRun = Boolean.parseBoolean(request.getParameter("dryRun"));
        response.setContentType("text/event-stream");
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Cache-Control", "no-cache");
        response.setHeader("Connection", "keep-alive");
        response.setHeader("X-Accel-Buffering", "no");
        final PrintWriter writer = response.getWriter();
        try {
            switch (target.getAction()) {
                case "add":
                    final String pagePath = target.getPagePath();
                    final ActivationFilters filters = ActivationFilters.from(request);
                    treeActivationService.activateTree(
                            pagePath,
                            filters,
                            dryRun,
                            (eventName, jsonData) -> {
                                writer.write("event: " + eventName + "\n");
                                writer.write("data: " + jsonData + "\n\n");
                                writer.flush();
                            }
                    );
                    break;
                case "invalidate":
                    treeActivationService.invalidate(
                            target.getPagePath(),
                            (eventName, jsonData) -> {
                                writer.write("event: " + eventName + "\n");
                                writer.write("data: " + jsonData + "\n\n");
                                writer.flush();
                            });
                    break;
                default:
                    break;
            }

        } catch (InterruptedException e) {
            response.setStatus(SlingHttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            Thread.currentThread().interrupt();
            log.error("Tree activation failed for {}", target.getPagePath(), e);
            writer.write("event: error\n");
            writer.flush();
        } catch (Exception e) {
            response.setStatus(SlingHttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            log.error("Tree activation failed for {}", target.getPagePath(), e);
            writer.write("event: error\n");
            writer.flush();
        }
    }

    /**
     * Extracts {@code targetPage} and {@code action} from {@code request}, normalizing
     * {@code targetPage} to start with {@code /}. Returns {@code null} when
     * {@code targetPage} is blank.
     *
     * @param request the incoming Sling HTTP request
     * @return a {@link RequestTarget} holding the requested action and normalized
     * path, or {@code null} if {@code targetPage} is blank
     */
    private RequestTarget resolveTarget(SlingHttpServletRequest request) {
        final String paramPath = request.getParameter("targetPage");
        if (StringUtils.isNotBlank(paramPath)) {
            String action = request.getParameter("action");
            String normalizedPath = paramPath.startsWith("/") ? paramPath : "/" + paramPath;
            return new RequestTarget(action, normalizedPath);
        }
        return null;
    }

    /**
     * Resolved target parameters extracted from a replication POST request.
     */
    private static final class RequestTarget {

        private final String action;
        private final String pagePath;

        /**
         * Creates a new {@link RequestTarget}.
         *
         * @param action   requested replication action ({@code "add"} or {@code "invalidate"})
         * @param pagePath normalized repository root path starting with {@code /}
         */
        private RequestTarget(final String action, final String pagePath) {
            this.action = action;
            this.pagePath = pagePath;
        }

        public String getAction() {
            return action;
        }

        public String getPagePath() {
            return pagePath;
        }
    }
}
