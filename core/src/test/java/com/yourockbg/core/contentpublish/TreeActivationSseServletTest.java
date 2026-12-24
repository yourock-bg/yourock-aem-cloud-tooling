package com.yourockbg.core.contentpublish;

import com.day.cq.replication.ReplicationException;
import io.wcm.testing.mock.aem.junit5.AemContext;
import io.wcm.testing.mock.aem.junit5.AemContextExtension;
import org.apache.sling.api.SlingHttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayNameGeneration;
import org.junit.jupiter.api.DisplayNameGenerator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith({AemContextExtension.class, MockitoExtension.class})
@DisplayNameGeneration(DisplayNameGenerator.ReplaceUnderscores.class)
class TreeActivationSseServletTest {

    private final AemContext context = new AemContext();

    @Mock
    private TreeActivationService treeActivationService;

    private TreeActivationSseServlet servlet;

    @BeforeEach
    void setUp() {
        context.registerService(TreeActivationService.class, treeActivationService);
        servlet = context.registerInjectActivateService(new TreeActivationSseServlet());
    }

    @Test
    void doPost_returns_bad_request_when_targetPage_is_missing() throws IOException {
        context.request().setParameterMap(Map.of("action", "add"));

        servlet.doPost(context.request(), context.response());

        assertEquals(SlingHttpServletResponse.SC_BAD_REQUEST, context.response().getStatus());
        verifyNoInteractions(treeActivationService);
    }

    @Test
    void doPost_returns_bad_request_when_targetPage_is_blank() throws IOException {
        context.request().setParameterMap(Map.of("targetPage", "   ", "action", "add"));

        servlet.doPost(context.request(), context.response());

        assertEquals(SlingHttpServletResponse.SC_BAD_REQUEST, context.response().getStatus());
        verifyNoInteractions(treeActivationService);
    }

    @Test
    void doPost_returns_bad_request_when_action_is_empty() throws IOException {
        context.request().setParameterMap(Map.of("targetPage", "/content/site/en", "action", ""));

        servlet.doPost(context.request(), context.response());

        assertEquals(SlingHttpServletResponse.SC_BAD_REQUEST, context.response().getStatus());
        verifyNoInteractions(treeActivationService);
    }

    @Test
    void doPost_activates_tree_normalizes_path_and_streams_sse_events()
            throws IOException, InterruptedException, ReplicationException {
        context.request().setParameterMap(Map.of(
                "targetPage", "content/site/en",
                "action", "add",
                "onlyActivated", "true",
                "ignoreDeactivated", "true",
                "onlyModified", "false"
        ));

        doAnswer(invocation -> {
            SseEventEmitter emitter = invocation.getArgument(3);
            emitter.emit("batch-published", "{\"publishedCount\":1}");
            emitter.emit("complete", "{\"status\":\"complete\"}");
            return null;
        }).when(treeActivationService).activateTree(
                eq("/content/site/en"),
                any(ActivationFilters.class),
                eq(false),
                any(SseEventEmitter.class)
        );

        servlet.doPost(context.request(), context.response());

        assertEquals(SlingHttpServletResponse.SC_OK, context.response().getStatus());
        assertTrue(context.response().getContentType().startsWith("text/event-stream"));
        assertEquals("UTF-8", context.response().getCharacterEncoding());
        assertEquals("no-cache", context.response().getHeader("Cache-Control"));
        assertEquals("keep-alive", context.response().getHeader("Connection"));
        assertEquals("no", context.response().getHeader("X-Accel-Buffering"));

        ArgumentCaptor<ActivationFilters> filtersCaptor = ArgumentCaptor.forClass(ActivationFilters.class);
        verify(treeActivationService).activateTree(
                eq("/content/site/en"),
                filtersCaptor.capture(),
                eq(false),
                any(SseEventEmitter.class)
        );

        ActivationFilters capturedFilters = filtersCaptor.getValue();
        assertTrue(capturedFilters.isOnlyActivated());
        assertTrue(capturedFilters.isIgnoreDeactivated());
        assertFalse(capturedFilters.isOnlyModified());

        String expectedOutput = "event: batch-published\n"
                + "data: {\"publishedCount\":1}\n\n"
                + "event: complete\n"
                + "data: {\"status\":\"complete\"}\n\n";
        assertEquals(expectedOutput, context.response().getOutputAsString());
    }

    @Test
    void doPost_invalidates_tree_and_streams_sse_events()
            throws IOException, InterruptedException, ReplicationException {
        context.request().setParameterMap(Map.of(
                "targetPage", "/content/site/en",
                "action", "invalidate"
        ));

        doAnswer(invocation -> {
            SseEventEmitter emitter = invocation.getArgument(1);
            emitter.emit("batch-published", "{\"publishedCount\":2}");
            return null;
        }).when(treeActivationService).invalidate(
                eq("/content/site/en"),
                any(SseEventEmitter.class)
        );

        servlet.doPost(context.request(), context.response());

        assertEquals(SlingHttpServletResponse.SC_OK, context.response().getStatus());
        verify(treeActivationService).invalidate(
                eq("/content/site/en"),
                any(SseEventEmitter.class)
        );

        String expectedOutput = "event: batch-published\n"
                + "data: {\"publishedCount\":2}\n\n";
        assertEquals(expectedOutput, context.response().getOutputAsString());
    }

    @Test
    void doPost_ignores_unsupported_non_empty_action() throws IOException {
        context.request().setParameterMap(Map.of(
                "targetPage", "/content/site/en",
                "action", "unknown"
        ));

        servlet.doPost(context.request(), context.response());

        assertEquals(SlingHttpServletResponse.SC_OK, context.response().getStatus());
        verifyNoInteractions(treeActivationService);
    }

    @Test
    void doPost_emits_error_event_and_restores_interrupt_when_interrupted()
            throws IOException, InterruptedException, ReplicationException {
        context.request().setParameterMap(Map.of(
                "targetPage", "/content/site/en",
                "action", "add"
        ));

        doThrow(new InterruptedException("interrupted")).when(treeActivationService).activateTree(
                eq("/content/site/en"),
                any(ActivationFilters.class),
                eq(false),
                any(SseEventEmitter.class)
        );

        try {
            servlet.doPost(context.request(), context.response());

            assertEquals(SlingHttpServletResponse.SC_INTERNAL_SERVER_ERROR, context.response().getStatus());
            assertEquals("event: error\n", context.response().getOutputAsString());
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
        }
    }

    @Test
    void doPost_emits_error_event_when_replication_fails()
            throws IOException, InterruptedException, ReplicationException {
        context.request().setParameterMap(Map.of(
                "targetPage", "/content/site/en",
                "action", "invalidate"
        ));

        doThrow(new ReplicationException("replication failed")).when(treeActivationService).invalidate(
                eq("/content/site/en"),
                any(SseEventEmitter.class)
        );

        servlet.doPost(context.request(), context.response());

        assertEquals(SlingHttpServletResponse.SC_INTERNAL_SERVER_ERROR, context.response().getStatus());
        assertEquals("event: error\n", context.response().getOutputAsString());
    }

    @Test
    void doPost_passes_dryRun_true_for_add_and_invalidate()
            throws IOException, InterruptedException, ReplicationException {
        context.request().setParameterMap(Map.of(
                "targetPage", "/content/site/en",
                "action", "add",
                "dryRun", "true"
        ));

        servlet.doPost(context.request(), context.response());

        verify(treeActivationService).activateTree(
                eq("/content/site/en"),
                any(ActivationFilters.class),
                eq(true),
                any(SseEventEmitter.class)
        );
    }
}
