package com.yourockbg.core.cdn;

import org.junit.jupiter.api.DisplayNameGeneration;
import org.junit.jupiter.api.DisplayNameGenerator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayNameGeneration(DisplayNameGenerator.ReplaceUnderscores.class)
class CdnPurgeKeyServiceTest {

    private static final String VALID_ENV = "prod";
    private static final String VALID_PURGE_KEY = "secret-purge-key";
    private static final String EXPECTED_ERROR_MESSAGE =
            "Properties [environment] and [purgeKey] can't be null or empty.";

    @Mock
    private CdnPurgeKeyService.CdnPurgeKeyConfig config;

    @Test
    void constructor_sets_env_and_purgeKey_for_valid_config() {
        when(config.environment()).thenReturn(VALID_ENV);
        when(config.purgeKey()).thenReturn(VALID_PURGE_KEY);

        CdnPurgeKeyService service = new CdnPurgeKeyService(config);

        assertEquals(VALID_ENV, service.getEnv());
        assertEquals(VALID_PURGE_KEY, service.getPurgeKey());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\t"})
    void constructor_throws_IllegalStateException_when_environment_is_blank(String environment) {
        when(config.environment()).thenReturn(environment);
        when(config.purgeKey()).thenReturn(VALID_PURGE_KEY);

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> new CdnPurgeKeyService(config)
        );

        assertEquals(EXPECTED_ERROR_MESSAGE, exception.getMessage());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\t"})
    void constructor_throws_IllegalStateException_when_purgeKey_is_blank(String purgeKey) {
        when(config.environment()).thenReturn(VALID_ENV);
        when(config.purgeKey()).thenReturn(purgeKey);

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> new CdnPurgeKeyService(config)
        );

        assertEquals(EXPECTED_ERROR_MESSAGE, exception.getMessage());
    }

    @Test
    void constructor_throws_IllegalStateException_when_both_properties_are_null() {
        when(config.environment()).thenReturn(null);
        when(config.purgeKey()).thenReturn(null);

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> new CdnPurgeKeyService(config)
        );

        assertEquals(EXPECTED_ERROR_MESSAGE, exception.getMessage());
    }
}
