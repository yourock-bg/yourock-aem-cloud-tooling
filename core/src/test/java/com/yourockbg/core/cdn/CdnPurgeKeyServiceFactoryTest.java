package com.yourockbg.core.cdn;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayNameGeneration;
import org.junit.jupiter.api.DisplayNameGenerator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayNameGeneration(DisplayNameGenerator.ReplaceUnderscores.class)
class CdnPurgeKeyServiceFactoryTest {

    @Mock
    private CdnPurgeKeyService devService;

    @Mock
    private CdnPurgeKeyService prodService;

    @Mock
    private CdnPurgeKeyService duplicateDevService;

    private CdnPurgeKeyServiceFactory factory;

    @BeforeEach
    void setUp() {
        factory = new CdnPurgeKeyServiceFactory();
    }

    @Test
    void getAvailablePurgeKeys_returns_empty_map_when_no_services_are_bound() {
        assertTrue(factory.getAvailablePurgeKeys().isEmpty());
    }

    @Test
    void bindPurgeKeyService_registers_services_by_environment() {
        when(devService.getPurgeKey()).thenReturn("dev-key");
        when(prodService.getPurgeKey()).thenReturn("prod-key");

        factory.bindPurgeKeyService(devService, Map.of("environment", "dev"));
        factory.bindPurgeKeyService(prodService, Map.of("environment", "prod"));

        assertEquals(Map.of("dev", "dev-key", "prod", "prod-key"), factory.getAvailablePurgeKeys());
    }

    @Test
    void bindPurgeKeyService_does_not_overwrite_existing_environment_service() {
        when(devService.getPurgeKey()).thenReturn("first-dev-key");

        factory.bindPurgeKeyService(devService, Map.of("environment", "dev"));
        factory.bindPurgeKeyService(duplicateDevService, Map.of("environment", "dev"));

        assertEquals(Map.of("dev", "first-dev-key"), factory.getAvailablePurgeKeys());
    }

    @Test
    void bindPurgeKeyService_uses_empty_string_when_environment_property_is_missing() {
        when(devService.getPurgeKey()).thenReturn("default-key");

        factory.bindPurgeKeyService(devService, Collections.emptyMap());

        assertEquals(Map.of("", "default-key"), factory.getAvailablePurgeKeys());
    }

    @Test
    void unbindPurgeKeyService_removes_service_for_environment() {
        when(prodService.getPurgeKey()).thenReturn("prod-key");

        factory.bindPurgeKeyService(devService, Map.of("environment", "dev"));
        factory.bindPurgeKeyService(prodService, Map.of("environment", "prod"));

        factory.unbindPurgeKeyService(devService, Map.of("environment", "dev"));

        assertEquals(Map.of("prod", "prod-key"), factory.getAvailablePurgeKeys());
    }

    @Test
    void unbindPurgeKeyService_ignores_unknown_or_missing_environment() {
        when(devService.getPurgeKey()).thenReturn("dev-key");
        factory.bindPurgeKeyService(devService, Map.of("environment", "dev"));

        factory.unbindPurgeKeyService(prodService, Map.of("environment", "prod"));
        factory.unbindPurgeKeyService(prodService, Collections.emptyMap());

        assertEquals(Map.of("dev", "dev-key"), factory.getAvailablePurgeKeys());
    }
}
