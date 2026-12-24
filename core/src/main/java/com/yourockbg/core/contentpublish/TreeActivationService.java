package com.yourockbg.core.contentpublish;

import com.day.cq.dam.api.Asset;
import com.day.cq.replication.*;
import com.day.cq.wcm.api.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yourockbg.core.ResourceResolverProvider;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.sling.api.resource.Resource;
import org.apache.sling.api.resource.ResourceResolver;
import org.apache.sling.distribution.DistributionRequestType;
import org.apache.sling.distribution.Distributor;
import org.apache.sling.distribution.SimpleDistributionRequest;
import org.apache.sling.resource.filter.ResourceFilterStream;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;

import javax.jcr.Session;
import java.io.IOException;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import static java.util.Objects.isNull;
import static java.util.Objects.nonNull;

/**
 * OSGi service for traversing an AEM content subtree, filtering {@code cq:Page}
 * resources, and executing batched activation or cache
 * invalidation while streaming progress via {@link SseEventEmitter}.
 *
 * <p>Tree activation ({@link #activateTree}) uses AEM's {@link Replicator} with
 * {@link ReplicationActionType#ACTIVATE}, whereas cache invalidation
 * ({@link #invalidate}) delegates to Sling Content Distribution's
 * {@link Distributor} with {@link DistributionRequestType#INVALIDATE} targeting
 * the {@code "publish"} agent. Resources are collected using
 * {@link ResourceFilterStream} and submitted in batches of up to 10 paths.</p>
 *
 * @author martinknyazyan
 */
@Component(service = TreeActivationService.class, immediate = true)
public class TreeActivationService {
    private static final String EVENT_BATCH_PUBLISHED = "batch-published";
    private static final String EVENT_SKIPPED = "skipped";
    private static final String EVENT_COMPLETE = "complete";
    private static final int SSE_BATCH_SIZE = 10;
    private static final String FILTER_EXPR = "[jcr:primaryType] == 'cq:Page'";
    private static final String SUBSERVICE = "yourock-content-service";
    private static final ObjectMapper mapper = new ObjectMapper();

    @Reference
    private Distributor distributor;

    @Reference
    private Replicator replicator;

    @Reference
    private ResourceResolverProvider resolverProvider;

    /**
     * Traverses the subtree rooted at {@code rootPath}, evaluates each
     * {@code cq:Page} against {@code filters}, and
     * activates matching resources in batches via {@link Replicator}.
     *
     * <p>A {@code batch-published} {@link EmittableActivationEvent} is emitted
     * after each batch. If any resources were skipped, a {@code skipped}
     * {@link EmittableActivationEvent.SkippedEvent} containing the skipped paths is
     * emitted once replication finishes, followed by a terminal {@code complete}
     * {@link EmittableActivationEvent.CompletedEvent} summarizing published,
     * skipped, and failed counts. When {@code dryRun} is {@code true},
     * {@link Replicator#replicate} is skipped while all SSE events are still emitted.</p>
     *
     * @param rootPath repository path of the root page or folder to activate
     * @param filters  criteria determining which candidate resources are activated
     *                 versus skipped
     * @param dryRun   when {@code true}, simulates activation and emits SSE progress
     *                 events without invoking {@link Replicator}
     * @param emitter  callback receiving {@code batch-published}, {@code skipped},
     *                 and {@code complete} SSE events
     * @throws IOException              if JSON serialization or emitting an SSE event fails
     * @throws InterruptedException     if the thread is interrupted while waiting after a batch
     * @throws ReplicationException     if {@link Replicator#replicate} fails for a batch
     * @throws IllegalStateException    if {@code resolver} cannot be adapted to a {@link Session}
     *                                  or the root resource cannot be adapted to a
     *                                  {@link ResourceFilterStream}
     * @throws IllegalArgumentException if {@code rootPath} does not exist
     */
    public void activateTree(
            final String rootPath,
            final ActivationFilters filters,
            final boolean dryRun,
            final SseEventEmitter emitter) throws IOException, InterruptedException, ReplicationException {
        final ActivationState state = new ActivationState();
        state.setDistributionRequestType(DistributionRequestType.ADD);
        final List<String> batchPaths = new ArrayList<>(SSE_BATCH_SIZE);
        try (final ResourceResolver resourceResolver = resolverProvider.getResourceResolver(SUBSERVICE)) {
            replicateBatch(resourceResolver, rootPath, emitter, batchPaths, state, filters, dryRun);
        }
    }

    /**
     * Traverses the subtree rooted at {@code rootPath} and submits matching
     * {@code cq:Page} resources for dispatcher/publish cache
     * invalidation via {@link Distributor} on the {@code "publish"} agent.
     *
     * <p>Only resources that are currently activated and not deactivated
     * ({@code onlyActivated = true}, {@code ignoreDeactivated = true},
     * {@code onlyModified = false}) are invalidated. Each emitted batch event is
     * followed by a 200 ms pause before continuing.</p>
     *
     * @param rootPath repository path of the root page or folder to invalidate
     * @param emitter  callback receiving {@code batch-published} and {@code complete}
     *                 SSE events
     * @throws IOException              if JSON serialization or emitting an SSE event fails
     * @throws InterruptedException     if the thread is interrupted during the 200 ms
     *                                  post-batch pause
     * @throws ReplicationException     declared by the shared batch pipeline; not raised
     *                                  by {@link DistributionRequestType#INVALIDATE}
     * @throws IllegalStateException    if {@code resolver} cannot be adapted to a {@link Session}
     *                                  or the root resource cannot be adapted to a
     *                                  {@link ResourceFilterStream}
     * @throws IllegalArgumentException if {@code rootPath} does not exist
     */
    public void invalidate(final String rootPath,
                           final SseEventEmitter emitter) throws IOException, InterruptedException, ReplicationException {
        final List<String> batchPaths = new ArrayList<>(SSE_BATCH_SIZE);
        final ActivationState state = new ActivationState();
        state.setDistributionRequestType(DistributionRequestType.INVALIDATE);
        final ActivationFilters filters = new ActivationFilters(true, true, false);
        try (final ResourceResolver resourceResolver = resolverProvider.getResourceResolver(SUBSERVICE)) {
            replicateBatch(resourceResolver, rootPath, emitter, batchPaths, state, filters, false);
        }
    }

    /**
     * Collects candidate resources under {@code rootPath}, applies {@code filters},
     * flushes batches of {@value #SSE_BATCH_SIZE} paths (plus any trailing partial
     * batch), emits a {@code skipped} event with skipped paths for {@code ADD}
     * requests if any were skipped, and emits the final {@code complete} event.
     *
     * @param resolver   resource resolver used to adapt to a JCR {@link Session}
     *                   and resolve resources
     * @param rootPath   repository path of the root page or folder to traverse
     * @param emitter    callback receiving {@code batch-published}, {@code skipped},
     *                   and {@code complete} SSE events
     * @param batchPaths mutable list accumulating resource paths for the current batch
     * @param state      mutable per-invocation counters, skipped paths, and
     *                   distribution request type
     * @param filters    criteria determining which candidate resources are processed
     *                   versus skipped
     * @param dryRun     when {@code true}, skips {@link Replicator} and {@link Distributor}
     *                   calls while still updating counts and emitting SSE events
     * @throws IOException              if JSON serialization or emitting an SSE event fails
     * @throws InterruptedException     if the thread is interrupted while waiting after a batch
     * @throws ReplicationException     if {@link Replicator#replicate} fails for a batch
     * @throws IllegalStateException    if {@code resolver} cannot be adapted to a {@link Session}
     *                                  or the root resource cannot be adapted to a
     *                                  {@link ResourceFilterStream}
     * @throws IllegalArgumentException if {@code rootPath} does not exist
     */
    private void replicateBatch(ResourceResolver resolver, String rootPath, SseEventEmitter emitter, List<String> batchPaths, ActivationState state, ActivationFilters filters, boolean dryRun) throws IOException, InterruptedException, ReplicationException {
        final Stream<Resource> resourceStream = getResourceStream(resolver, rootPath);
        final Iterator<Resource> iterator = resourceStream.iterator();
        while (iterator.hasNext()) {
            final Resource resource = iterator.next();
            if (!shouldActivate(resource, filters)) {
                state.skippedCount++;
                if (state.distributionRequestType == DistributionRequestType.ADD) {
                    state.skippedPaths.add(resource.getPath());
                }
                continue;
            }
            batchPaths.add(resource.getPath());
            if (batchPaths.size() == SSE_BATCH_SIZE) {
                replicateBatch(resolver, batchPaths, state, emitter, dryRun);
            }
        }
        if (!batchPaths.isEmpty()) {
            replicateBatch(resolver, batchPaths, state, emitter, dryRun);
        }
        if (state.distributionRequestType == DistributionRequestType.ADD && CollectionUtils.isNotEmpty(state.skippedPaths)) {
            final var skippedEvent = new EmittableActivationEvent.SkippedEvent(List.copyOf(state.skippedPaths));
            emitter.emit(EVENT_SKIPPED, mapper.writeValueAsString(skippedEvent));
        }
        final var completedEvent = new EmittableActivationEvent.CompletedEvent(
                EVENT_COMPLETE, rootPath, state.publishedCount, state.skippedCount, state.failedCount
        );
        emitter.emit(EVENT_COMPLETE, mapper.writeValueAsString(completedEvent));
    }

    /**
     * Resolves {@code rootPath} and collects all {@code cq:Page} resources in its subtree using {@link ResourceFilterStream}.
     *
     * @param resolver resource resolver used to validate the JCR {@link Session} and
     *                 resolve {@code rootPath}
     * @param rootPath repository path of the root resource whose subtree is traversed
     * @return unmodifiable list of {@code cq:Page} resources
     * found under {@code rootPath}
     * @throws IllegalStateException    if {@code resolver} cannot be adapted to a {@link Session}
     *                                  or the root resource cannot be adapted to a
     *                                  {@link ResourceFilterStream}
     * @throws IllegalArgumentException if {@code rootPath} does not exist
     */
    private Stream<Resource> getResourceStream(final ResourceResolver resolver,
                                               final String rootPath) {
        final Session session = resolver.adaptTo(Session.class);
        if (session == null) {
            throw new IllegalStateException("Unable to adapt ResourceResolver to JCR Session");
        }
        final Resource rootResource = resolver.getResource(rootPath);
        if (rootResource == null) {
            throw new IllegalArgumentException("Root path does not exist: " + rootPath);
        }
        final ResourceFilterStream resourceFilterStream = rootResource.adaptTo(ResourceFilterStream.class);
        if (isNull(resourceFilterStream)) {
            throw new IllegalStateException("Unable to adapt root resource to ResourceFilterStream.");
        }
        resourceFilterStream.setBranchSelector(FILTER_EXPR);
        resourceFilterStream.setChildSelector(FILTER_EXPR);
        return resourceFilterStream.stream();
    }

    /**
     * Dispatches a single accumulated batch according to {@code state.distributionRequestType},
     * updates {@code state.publishedCount}, emits a {@code batch-published} SSE event,
     * and clears {@code batchPaths} in a {@code finally} block.
     *
     * @param resourceResolver resource resolver used to obtain the JCR {@link Session}
     *                         or execute distribution
     * @param batchPaths       list of resource paths in the current batch; cleared
     *                         before returning
     * @param state            mutable per-invocation state supplying the distribution
     *                         mode and tracking the published count
     * @param emitter          callback receiving the {@code batch-published} SSE event
     * @param dryRun           when {@code true}, skips {@link Replicator#replicate} and
     *                         {@link Distributor#distribute} while still updating
     *                         {@code state.publishedCount} and emitting the batch event
     * @throws IOException          if JSON serialization or emitting the SSE event fails
     * @throws InterruptedException if the thread is interrupted during the post-batch delay
     * @throws ReplicationException if {@link Replicator#replicate} fails while
     *                              activating the batch
     */
    private void replicateBatch(final ResourceResolver resourceResolver,
                                final List<String> batchPaths,
                                final ActivationState state,
                                final SseEventEmitter emitter,
                                boolean dryRun) throws IOException, InterruptedException, ReplicationException {
        try {
            switch (state.distributionRequestType) {
                case ADD:
                    if (!dryRun) {
                        replicator.replicate(resourceResolver.adaptTo(Session.class),
                                ReplicationActionType.ACTIVATE,
                                batchPaths.toArray(String[]::new),
                                new ReplicationOptions());
                    }
                    state.publishedCount += batchPaths.size();
                    emitBatchEvent(emitter, state.publishedCount, batchPaths, -1);
                    break;
                case INVALIDATE:
                    distributor.distribute("publish", resourceResolver,
                            new SimpleDistributionRequest(DistributionRequestType.INVALIDATE, false, batchPaths.toArray(String[]::new)));
                    state.publishedCount += batchPaths.size();
                    emitBatchEvent(emitter, state.publishedCount, batchPaths, 200);
                    break;
                default:
                    break;
            }
        } finally {
            batchPaths.clear();
        }
    }

    /**
     * Determines whether {@code resource} satisfies {@code filters}. Returns
     * {@code false} immediately if the resource cannot be adapted to a
     * {@link ReplicationStatus}.
     *
     * @param resource candidate {@code cq:Page} resource to evaluate
     * @param filters  filter flags controlling activation eligibility
     * @return {@code true} if {@code resource} adapts to a {@link ReplicationStatus}
     * and satisfies all active filter criteria; {@code false} otherwise
     */
    private boolean shouldActivate(final Resource resource, final ActivationFilters filters) {
        boolean doActivate = true;
        final ReplicationStatus status = resource.adaptTo(ReplicationStatus.class);
        if (isNull(status)) {
            return false;
        }
        final boolean isActivated = status.isActivated();
        final boolean isDeactivated = status.isDeactivated();
        final Date lastModified = getLastModified(resource);
        final boolean isModified = isActivated && lastModified.compareTo(status.getLastPublished().getTime()) > 0;
        if (filters.isOnlyModified() && !isModified) {
            doActivate = false;
        }
        if (filters.isOnlyActivated() && !isActivated) {
            doActivate = false;
        }
        if (filters.isIgnoreDeactivated() && isDeactivated) {
            doActivate = false;
        }
        return doActivate;
    }

    /**
     * Extracts the last-modified {@link Date} from a {@link Page} or {@link Asset}
     * resource, falling back to {@link Instant#EPOCH} when unavailable.
     *
     * @param resource resource to inspect, expected to adapt to a {@link Page} or
     *                 {@link Asset}
     * @return the resource's last-modified {@link Date}, or {@link Instant#EPOCH}
     * if unavailable
     */
    private Date getLastModified(final Resource resource) {
        final Page page = resource.adaptTo(Page.class);
        if (nonNull(page)) {
            return Optional.ofNullable(page.getLastModified())
                    .map(Calendar::getTime)
                    .orElse(Date.from(Instant.EPOCH));
        }
        final Asset asset = resource.adaptTo(Asset.class);
        return Optional.ofNullable(asset)
                .map(Asset::getLastModified)
                .map(epoch -> Date.from(Instant.ofEpochMilli(epoch)))
                .orElse(Date.from(Instant.EPOCH));
    }

    /**
     * Serializes an {@link EmittableActivationEvent} for the current batch, emits it
     * under {@code batch-published}, and sleeps for {@code delayInMillis} if positive.
     *
     * @param emitter        callback receiving the {@code batch-published} SSE event
     * @param totalPublished cumulative number of resources published so far in the
     *                       current operation
     * @param recentPaths    resource paths included in the current batch
     * @param delayInMillis  post-emit sleep duration in milliseconds; no delay is
     *                       applied if {@code <= 0}
     * @throws IOException          if JSON serialization or emitting the SSE event fails
     * @throws InterruptedException if the thread is interrupted while sleeping for
     *                              {@code delayInMillis}
     */
    private void emitBatchEvent(final SseEventEmitter emitter,
                                int totalPublished,
                                final List<String> recentPaths,
                                final int delayInMillis)
            throws IOException, InterruptedException {
        final EmittableActivationEvent event = new EmittableActivationEvent(
                "In Progress", totalPublished, recentPaths.size(), List.copyOf(recentPaths)
        );
        final String eventStr = mapper.writeValueAsString(event);
        emitter.emit(EVENT_BATCH_PUBLISHED, eventStr);
        if (delayInMillis > 0) {
            TimeUnit.MILLISECONDS.sleep(delayInMillis);
        }
    }

    /**
     * Mutable per-invocation counters, skipped paths, and distribution mode shared
     * across batches during a single {@link #activateTree} or {@link #invalidate} run.
     */
    private static final class ActivationState {
        int publishedCount;
        int skippedCount;
        int failedCount;
        final List<String> skippedPaths = new ArrayList<>();
        DistributionRequestType distributionRequestType;

        private void setDistributionRequestType(final DistributionRequestType distributionRequestType) {
            this.distributionRequestType = distributionRequestType;
        }
    }
}
