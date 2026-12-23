package com.yourockbg.core.contentpublish;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * JSON-serializable Server-Sent Events (SSE) payload describing a single batch
 * of resources processed during tree replication or invalidation (emitted under
 * the {@code batch-published} event name).
 *
 * @author martinknyazyan
 */
public final class EmittableActivationEvent {

    private final String status;
    private final int publishedCount;
    private final int batchSize;
    private final List<String> paths;

    /**
     * Creates a new {@link EmittableActivationEvent}.
     *
     * @param status         human-readable status label for the ongoing operation
     *                       (for example, {@code "In Progress"})
     * @param publishedCount cumulative count of resources processed across all batches
     *                       so far in the current operation
     * @param batchSize      number of resource paths included in this batch
     * @param paths          repository paths of the resources included in this batch
     */
    @JsonCreator
    public EmittableActivationEvent(@JsonProperty final String status,
                                    @JsonProperty final int publishedCount,
                                    @JsonProperty final int batchSize,
                                    @JsonProperty final List<String> paths) {
        this.status = status;
        this.publishedCount = publishedCount;
        this.batchSize = batchSize;
        this.paths = paths;
    }

    public String getStatus() {
        return status;
    }

    public int getPublishedCount() {
        return publishedCount;
    }

    public int getBatchSize() {
        return batchSize;
    }

    public List<String> getPaths() {
        return paths;
    }

    /**
     * JSON-serializable Server-Sent Events (SSE) payload representing the final
     * summary emitted after all batches finish (emitted under the {@code complete}
     * event name).
     */
    public static final class CompletedEvent {

        private final String status;
        private final String rootPath;
        private final int published;
        private final int skipped;
        private final int failed;

        /**
         * Creates a new {@link CompletedEvent}.
         *
         * @param status    terminal status label (for example, {@code "completed"})
         * @param rootPath  normalized repository root path on which the operation ran
         * @param published total number of resources submitted for replication or invalidation
         * @param skipped   total number of candidate resources skipped by filters or
         *                  missing a {@link com.day.cq.replication.ReplicationStatus}
         * @param failed    total number of resources that failed to process
         */
        @JsonCreator
        public CompletedEvent(@JsonProperty final String status,
                              @JsonProperty final String rootPath,
                              @JsonProperty final int published,
                              @JsonProperty final int skipped,
                              @JsonProperty final int failed) {
            this.status = status;
            this.rootPath = rootPath;
            this.published = published;
            this.skipped = skipped;
            this.failed = failed;
        }

        public String getStatus() {
            return status;
        }

        public String getRootPath() {
            return rootPath;
        }

        public int getPublished() {
            return published;
        }

        public int getSkipped() {
            return skipped;
        }

        public int getFailed() {
            return failed;
        }
    }

    /**
     * JSON-serializable Server-Sent Events (SSE) payload listing all resource paths
     * skipped during an {@code ADD} tree activation run (emitted under the
     * {@code skipped} event name).
     */
    public static final class SkippedEvent {

        private final List<String> paths;

        /**
         * Creates a new {@link SkippedEvent}.
         *
         * @param paths repository paths of the resources skipped during the run
         */
        @JsonCreator
        public SkippedEvent(@JsonProperty final List<String> paths) {
            this.paths = paths;
        }

        public List<String> getPaths() {
            return paths;
        }
    }
}
