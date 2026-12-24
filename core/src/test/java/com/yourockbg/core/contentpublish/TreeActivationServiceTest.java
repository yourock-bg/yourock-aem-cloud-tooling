package com.yourockbg.core.contentpublish;

import com.day.cq.replication.ReplicationActionType;
import com.day.cq.replication.ReplicationException;
import com.day.cq.replication.ReplicationOptions;
import com.day.cq.replication.ReplicationStatus;
import com.day.cq.replication.Replicator;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yourockbg.core.ResourceResolverProvider;
import io.wcm.testing.mock.aem.junit5.AemContext;
import io.wcm.testing.mock.aem.junit5.AemContextExtension;
import org.apache.sling.api.resource.Resource;
import org.apache.sling.api.resource.ResourceResolver;
import org.apache.sling.distribution.DistributionRequest;
import org.apache.sling.distribution.DistributionRequestType;
import org.apache.sling.distribution.Distributor;
import org.apache.sling.resource.filter.ResourceFilterStream;
import org.apache.sling.testing.mock.sling.ResourceResolverType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayNameGeneration;
import org.junit.jupiter.api.DisplayNameGenerator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import javax.jcr.Session;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith({AemContextExtension.class, MockitoExtension.class})
@DisplayNameGeneration(DisplayNameGenerator.ReplaceUnderscores.class)
class TreeActivationServiceTest {

    private static final String SUBSERVICE = "yourock-content-service";
    private static final String ROOT_PATH = "/content/site/en";
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final AemContext context = new AemContext(ResourceResolverType.JCR_MOCK);

    @Mock
    private Distributor distributor;

    @Mock
    private Replicator replicator;

    @Mock
    private ResourceResolverProvider resolverProvider;

    private TreeActivationService service;

    @BeforeEach
    void setUp() {
        context.registerService(Distributor.class, distributor);
        context.registerService(Replicator.class, replicator);
        context.registerService(ResourceResolverProvider.class, resolverProvider);
        service = context.registerInjectActivateService(new TreeActivationService());
    }

    @Test
    void activateTree_throws_IllegalStateException_when_session_is_null() {
        ResourceResolver mockResolver = mock(ResourceResolver.class);
        when(mockResolver.adaptTo(Session.class)).thenReturn(null);
        when(resolverProvider.getResourceResolver(SUBSERVICE)).thenReturn(mockResolver);

        ActivationFilters filters = new ActivationFilters(false, false, false);

        assertThrows(
                IllegalStateException.class,
                () -> service.activateTree(ROOT_PATH, filters, false, (event, data) -> { })
        );
        verifyNoInteractions(replicator);
    }

    @Test
    void activateTree_throws_IllegalArgumentException_when_rootPath_does_not_exist() {
        ResourceResolver resolver = nonClosingResolver();
        when(resolverProvider.getResourceResolver(SUBSERVICE)).thenReturn(resolver);

        ActivationFilters filters = new ActivationFilters(false, false, false);

        assertThrows(
                IllegalArgumentException.class,
                () -> service.activateTree("/content/missing", filters, false, (event, data) -> { })
        );
        verifyNoInteractions(replicator);
    }

    @Test
    void activateTree_throws_IllegalStateException_when_ResourceFilterStream_is_unavailable() {
        context.create().page(ROOT_PATH);
        ResourceResolver resolver = nonClosingResolver();
        when(resolverProvider.getResourceResolver(SUBSERVICE)).thenReturn(resolver);

        ActivationFilters filters = new ActivationFilters(false, false, false);

        assertThrows(
                IllegalStateException.class,
                () -> service.activateTree(ROOT_PATH, filters, false, (event, data) -> { })
        );
        verifyNoInteractions(replicator);
    }

    @Test
    void activateTree_batches_eligible_pages_and_emits_sse_events()
            throws IOException, InterruptedException, ReplicationException {
        List<Resource> pages = new ArrayList<>();
        Map<String, ReplicationStatus> statusByPath = new HashMap<>();

        for (int i = 1; i <= 11; i++) {
            String path = ROOT_PATH + "/page-" + i;
            Resource pageResource = context.create().page(path).adaptTo(Resource.class);
            pages.add(pageResource);
            statusByPath.put(path, mockStatus(true, false, Calendar.getInstance()));
        }

        String skippedPath = ROOT_PATH + "/skipped-no-status";
        Resource skippedResource = context.create().page(skippedPath).adaptTo(Resource.class);
        pages.add(skippedResource);

        ResourceResolver resolver = nonClosingResolver();
        registerFilterStream(pages);
        registerReplicationStatuses(statusByPath);
        when(resolverProvider.getResourceResolver(SUBSERVICE)).thenReturn(resolver);

        List<String> emittedEvents = new ArrayList<>();
        List<JsonNode> emittedPayloads = new ArrayList<>();

        service.activateTree(
                ROOT_PATH,
                new ActivationFilters(false, false, false),
                false,
                (eventName, jsonData) -> {
                    emittedEvents.add(eventName);
                    emittedPayloads.add(MAPPER.readTree(jsonData));
                }
        );

        ArgumentCaptor<String[]> pathsCaptor = ArgumentCaptor.forClass(String[].class);
        verify(replicator, times(2)).replicate(
                any(Session.class),
                eq(ReplicationActionType.ACTIVATE),
                pathsCaptor.capture(),
                any(ReplicationOptions.class)
        );
        assertEquals(10, pathsCaptor.getAllValues().get(0).length);
        assertEquals(1, pathsCaptor.getAllValues().get(1).length);

        assertEquals(List.of("batch-published", "batch-published", "skipped", "complete"), emittedEvents);
        assertEquals(10, emittedPayloads.get(0).get("publishedCount").asInt());
        assertEquals(10, emittedPayloads.get(0).get("batchSize").asInt());
        assertEquals(11, emittedPayloads.get(1).get("publishedCount").asInt());
        assertEquals(1, emittedPayloads.get(1).get("batchSize").asInt());
        assertEquals(List.of(skippedPath), MAPPER.convertValue(
                emittedPayloads.get(2).get("paths"),
                MAPPER.getTypeFactory().constructCollectionType(List.class, String.class)
        ));
        assertEquals(11, emittedPayloads.get(3).get("published").asInt());
        assertEquals(1, emittedPayloads.get(3).get("skipped").asInt());
        assertEquals(0, emittedPayloads.get(3).get("failed").asInt());
    }

    @Test
    void activateTree_applies_onlyModified_and_ignoreDeactivated_filters()
            throws IOException, InterruptedException, ReplicationException {
        Calendar older = Calendar.getInstance();
        older.setTimeInMillis(1_000_000L);
        Calendar newer = Calendar.getInstance();
        newer.setTimeInMillis(2_000_000L);

        String eligiblePath = ROOT_PATH + "/modified";
        Resource eligible = context.create().page(eligiblePath, null, Map.of("cq:lastModified", newer))
                .adaptTo(Resource.class);

        String unmodifiedPath = ROOT_PATH + "/unmodified";
        Resource unmodified = context.create().page(unmodifiedPath, null, Map.of("cq:lastModified", older))
                .adaptTo(Resource.class);

        String deactivatedPath = ROOT_PATH + "/deactivated";
        Resource deactivated = context.create().page(deactivatedPath, null, Map.of("cq:lastModified", newer))
                .adaptTo(Resource.class);

        Map<String, ReplicationStatus> statusByPath = Map.of(
                eligiblePath, mockStatus(true, false, older),
                unmodifiedPath, mockStatus(true, false, newer),
                deactivatedPath, mockStatus(true, true, older)
        );

        ResourceResolver resolver = nonClosingResolver();
        registerFilterStream(List.of(eligible, unmodified, deactivated));
        registerReplicationStatuses(statusByPath);
        when(resolverProvider.getResourceResolver(SUBSERVICE)).thenReturn(resolver);

        List<String> emittedEvents = new ArrayList<>();
        List<JsonNode> emittedPayloads = new ArrayList<>();

        service.activateTree(
                ROOT_PATH,
                new ActivationFilters(true, true, true),
                false,
                (eventName, jsonData) -> {
                    emittedEvents.add(eventName);
                    emittedPayloads.add(MAPPER.readTree(jsonData));
                }
        );

        ArgumentCaptor<String[]> pathsCaptor = ArgumentCaptor.forClass(String[].class);
        verify(replicator).replicate(
                any(Session.class),
                eq(ReplicationActionType.ACTIVATE),
                pathsCaptor.capture(),
                any(ReplicationOptions.class)
        );
        assertEquals(List.of(eligiblePath), List.of(pathsCaptor.getValue()));
        assertEquals(List.of("batch-published", "skipped", "complete"), emittedEvents);
        assertEquals(1, emittedPayloads.get(2).get("published").asInt());
        assertEquals(2, emittedPayloads.get(2).get("skipped").asInt());
    }

    @Test
    void invalidate_distributes_activated_pages_and_skips_inactive_ones()
            throws IOException, InterruptedException, ReplicationException {
        String activePath = ROOT_PATH + "/active";
        Resource active = context.create().page(activePath).adaptTo(Resource.class);

        String inactivePath = ROOT_PATH + "/inactive";
        Resource inactive = context.create().page(inactivePath).adaptTo(Resource.class);

        Map<String, ReplicationStatus> statusByPath = Map.of(
                activePath, mockStatus(true, false, Calendar.getInstance()),
                inactivePath, mockStatus(false, false, Calendar.getInstance())
        );

        ResourceResolver resolver = nonClosingResolver();
        registerFilterStream(List.of(active, inactive));
        registerReplicationStatuses(statusByPath);
        when(resolverProvider.getResourceResolver(SUBSERVICE)).thenReturn(resolver);

        List<String> emittedEvents = new ArrayList<>();
        List<JsonNode> emittedPayloads = new ArrayList<>();

        service.invalidate(ROOT_PATH, (eventName, jsonData) -> {
            emittedEvents.add(eventName);
            emittedPayloads.add(MAPPER.readTree(jsonData));
        });

        ArgumentCaptor<DistributionRequest> requestCaptor = ArgumentCaptor.forClass(DistributionRequest.class);
        verify(distributor).distribute(eq("publish"), eq(resolver), requestCaptor.capture());

        DistributionRequest request = requestCaptor.getValue();
        assertEquals(DistributionRequestType.INVALIDATE, request.getRequestType());
        assertEquals(List.of(activePath), List.of(request.getPaths()));

        assertEquals(List.of("batch-published", "complete"), emittedEvents);
        assertEquals(1, emittedPayloads.get(1).get("published").asInt());
        assertEquals(1, emittedPayloads.get(1).get("skipped").asInt());
        verifyNoInteractions(replicator);
    }

    @Test
    void activateTree_does_not_replicate_when_dryRun_is_true()
            throws IOException, InterruptedException, ReplicationException {
        String pagePath = ROOT_PATH + "/page-1";
        Resource pageResource = context.create().page(pagePath).adaptTo(Resource.class);

        ResourceResolver resolver = nonClosingResolver();
        registerFilterStream(List.of(pageResource));
        registerReplicationStatuses(Map.of(pagePath, mockStatus(true, false, Calendar.getInstance())));
        when(resolverProvider.getResourceResolver(SUBSERVICE)).thenReturn(resolver);

        List<String> emittedEvents = new ArrayList<>();
        List<JsonNode> emittedPayloads = new ArrayList<>();

        service.activateTree(
                ROOT_PATH,
                new ActivationFilters(false, false, false),
                true,
                (eventName, jsonData) -> {
                    emittedEvents.add(eventName);
                    emittedPayloads.add(MAPPER.readTree(jsonData));
                }
        );

        verifyNoInteractions(replicator, distributor);
        assertEquals(List.of("batch-published", "complete"), emittedEvents);
        assertEquals(1, emittedPayloads.get(0).get("publishedCount").asInt());
        assertEquals(1, emittedPayloads.get(1).get("published").asInt());
        assertEquals(0, emittedPayloads.get(1).get("skipped").asInt());
    }

    private void registerFilterStream(List<Resource> resources) {
        ResourceFilterStream filterStream = mock(ResourceFilterStream.class);
        when(filterStream.stream()).thenReturn(resources.stream());
        context.registerAdapter(Resource.class, ResourceFilterStream.class, filterStream);
    }

    private void registerReplicationStatuses(Map<String, ReplicationStatus> statusByPath) {
        Function<Resource, ReplicationStatus> adapter = resource -> statusByPath.get(resource.getPath());
        context.registerAdapter(Resource.class, ReplicationStatus.class, adapter);
    }

    private ResourceResolver nonClosingResolver() {
        ResourceResolver resolver = spy(context.resourceResolver());
        doNothing().when(resolver).close();
        return resolver;
    }

    private ReplicationStatus mockStatus(boolean activated, boolean deactivated, Calendar lastPublished) {
        ReplicationStatus status = mock(ReplicationStatus.class);
        when(status.isActivated()).thenReturn(activated);
        when(status.isDeactivated()).thenReturn(deactivated);
        lenient().when(status.getLastPublished()).thenReturn(lastPublished);
        return status;
    }
}
