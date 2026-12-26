package com.yourockbg.core;

import io.wcm.testing.mock.aem.junit5.AemContext;
import io.wcm.testing.mock.aem.junit5.AemContextExtension;
import org.apache.http.client.config.RequestConfig;
import org.apache.http.client.methods.Configurable;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.sling.testing.mock.osgi.MockOsgi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayNameGeneration;
import org.junit.jupiter.api.DisplayNameGenerator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

@ExtendWith(AemContextExtension.class)
@DisplayNameGeneration(DisplayNameGenerator.ReplaceUnderscores.class)
class HttpClientProviderTest {

    private final AemContext context = new AemContext();

    private HttpClientProvider provider;

    @BeforeEach
    void setUp() {
        provider = context.registerInjectActivateService(HttpClientProvider.class);
    }

    @Test
    void getHttpClient_returns_non_null_singleton_instance() {
        CloseableHttpClient first = provider.getHttpClient();
        CloseableHttpClient second = provider.getHttpClient();

        assertNotNull(first);
        assertSame(first, second);
        assertSame(provider, context.getService(HttpClientProvider.class));
    }

    @Test
    void getHttpClient_configures_expected_request_timeouts() {
        CloseableHttpClient client = provider.getHttpClient();
        Configurable configurable = assertInstanceOf(Configurable.class, client);
        RequestConfig config = configurable.getConfig();

        assertNotNull(config);
        assertEquals(10000, config.getConnectionRequestTimeout());
        assertEquals(5000, config.getConnectTimeout());
        assertEquals(10000, config.getSocketTimeout());
    }

    @Test
    void deactivate_closes_http_client_quietly() {
        CloseableHttpClient client = provider.getHttpClient();

        assertDoesNotThrow(() -> MockOsgi.deactivate(provider, context.bundleContext()));
        assertDoesNotThrow(() -> MockOsgi.deactivate(provider, context.bundleContext()));
        assertThrows(IllegalStateException.class, () -> client.execute(new HttpGet("https://www.google.com")));
    }
}
