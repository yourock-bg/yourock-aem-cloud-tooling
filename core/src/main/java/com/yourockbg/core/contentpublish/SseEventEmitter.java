package com.yourockbg.core.contentpublish;

import java.io.IOException;

/**
 * Callback used by {@link TreeActivationService} to stream Server-Sent Events (SSE)
 * incrementally to a caller as tree replication or invalidation progresses.
 *
 * @author martinknyazyan
 */
@FunctionalInterface
public interface SseEventEmitter {

    /**
     * Emits a single SSE event with the specified event type and JSON payload.
     *
     * @param eventName the SSE {@code event:} name (such as {@code "batch-published"},
     *                  {@code "skipped"}, or {@code "complete"})
     * @param jsonData  the serialized JSON payload for the SSE {@code data:} field
     * @throws IOException if writing or flushing the event to the underlying stream fails
     */
    void emit(String eventName, String jsonData) throws IOException;
}
