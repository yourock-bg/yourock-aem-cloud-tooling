package com.yourockbg.core.cdn;

import com.yourockbg.core.HttpClientProvider;
import org.apache.commons.collections4.MapUtils;
import org.apache.commons.io.IOUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpUriRequest;
import org.apache.http.client.methods.RequestBuilder;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.util.EntityUtils;
import org.apache.sling.api.SlingHttpServletRequest;
import org.apache.sling.api.SlingHttpServletResponse;
import org.apache.sling.api.servlets.HttpConstants;
import org.apache.sling.api.servlets.SlingAllMethodsServlet;
import org.apache.sling.servlets.annotations.SlingServletPaths;
import org.apache.sling.servlets.annotations.SlingServletResourceTypes;
import org.apache.tika.mime.MimeTypes;
import org.osgi.service.component.annotations.Activate;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.servlet.Servlet;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;

import static java.util.Objects.nonNull;

/**
 * Sling servlet handling CDN cache purge form submissions at {@link #PATH}.
 *
 * @author martinknyazyan
 */
@SlingServletResourceTypes(
        resourceTypes = {},
        methods = HttpConstants.METHOD_GET
)
@SlingServletPaths(PurgeCacheFormHandler.PATH)
@Component(
        service = Servlet.class,
        immediate = true
)
public class PurgeCacheFormHandler extends SlingAllMethodsServlet {

    public static final String METHOD_PURGE = "PURGE";
    private static final String HEADER_AEM_PURGE_KEY = "X-AEM-Purge-Key";
    private static final String HEADER_AEM_PURGE = "X-AEM-Purge";
    private static final String HEADER_SURROGATE_KEY = "Surrogate-Key";
    private static final Logger log = LoggerFactory.getLogger(PurgeCacheFormHandler.class);

    /**
     * Servlet path at which CDN cache purge POST requests are handled.
     */
    static final String PATH = "/bin/cdn/cache/flush";

    private final HttpClientProvider httpClientProvider;

    /**
     * Creates a new {@link PurgeCacheFormHandler} using the given {@link HttpClientProvider}.
     *
     * @param httpClientProvider provider supplying the shared {@link CloseableHttpClient}
     */
    @Activate
    public PurgeCacheFormHandler(final @Reference HttpClientProvider httpClientProvider) {
        this.httpClientProvider = httpClientProvider;
    }

    /**
     * Handles CDN cache purge POST requests by validating parameters, executing the
     * {@code PURGE} HTTP request against the target host, and returning HTTP {@code 200}
     * on success, {@code 400} for invalid parameters, the upstream status code and body
     * on non-200 responses, or {@code 500} if execution fails.
     *
     * @param request  the incoming Sling POST request containing purge parameters
     * @param response the Sling plain-text response
     * @throws ServletException if a servlet error occurs
     * @throws IOException      if writing to the response fails
     */
    @Override
    protected void doPost(SlingHttpServletRequest request, SlingHttpServletResponse response) throws ServletException, IOException {
        final PurgeCacheParams purgeCacheParams = PurgeCacheParams.from(request);
        if (log.isDebugEnabled()) {
            log.debug("Received purge request with params: {}", purgeCacheParams);
        }
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MimeTypes.PLAIN_TEXT);
        if (!purgeCacheParams.isValid()) {
            log.error("Invalid purge request received: {}", purgeCacheParams);
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().write("Environment Purge Key and Host are required");
            response.getWriter().flush();
            return;
        }
        CloseableHttpClient httpClient = httpClientProvider.getHttpClient();
        CloseableHttpResponse purgeResponse = null;
        try {
            final HttpUriRequest purgeRequest = buildRequest(purgeCacheParams);
            if (log.isDebugEnabled()) {
                log.debug("Executing purge request: {}", purgeRequest);
            }
            purgeResponse = httpClient.execute(purgeRequest);
            if (purgeResponse.getStatusLine().getStatusCode() != HttpServletResponse.SC_OK) {
                response.setStatus(purgeResponse.getStatusLine().getStatusCode());
                final String responseBody = EntityUtils.toString(purgeResponse.getEntity(), StandardCharsets.UTF_8);
                log.error("Purge request failed with status code {}, and body - {}", purgeResponse.getStatusLine().getStatusCode(), responseBody);
                response.getWriter().write(responseBody);
                return;
            }
            response.setStatus(HttpServletResponse.SC_OK);
        } catch (Exception e) {
            log.error("Error occurred while purging cache", e);
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            response.getWriter().write("Error occurred while purging cache.");
        } finally {
            if (nonNull(purgeResponse)) {
                EntityUtils.consumeQuietly(purgeResponse.getEntity());
                IOUtils.closeQuietly(purgeResponse);
            }
            response.getWriter().flush();
        }
    }

    /**
     * Builds the HTTP {@code PURGE} request for the given {@link PurgeCacheParams}.
     *
     * @param purgeCacheParams validated purge request parameters
     * @return the constructed {@link HttpUriRequest}
     */
    private HttpUriRequest buildRequest(final PurgeCacheParams purgeCacheParams) {
        final RequestBuilder requestBuilder = RequestBuilder.create(METHOD_PURGE)
                .setUri(URI.create(purgeCacheParams.getHost().trim()))
                .addHeader(HEADER_AEM_PURGE_KEY, purgeCacheParams.getPurgeKey())
                .addHeader(HEADER_AEM_PURGE, purgeCacheParams.getPurgeType().getValue());
        if (StringUtils.isNotBlank(purgeCacheParams.getSurrogateKey())) {
            requestBuilder.addHeader(HEADER_SURROGATE_KEY, purgeCacheParams.getSurrogateKey());
        }
        if (MapUtils.isNotEmpty(purgeCacheParams.getExtraHeaders())) {
            purgeCacheParams.getExtraHeaders()
                    .forEach(requestBuilder::addHeader);
        }
        return requestBuilder.build();
    }
}
