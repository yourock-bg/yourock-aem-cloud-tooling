package com.yourockbg.core.cdn;

import com.yourockbg.core.HttpClientProvider;
import io.wcm.testing.mock.aem.junit5.AemContext;
import io.wcm.testing.mock.aem.junit5.AemContextExtension;
import org.apache.http.Header;
import org.apache.http.StatusLine;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpUriRequest;
import org.apache.http.entity.StringEntity;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.tika.mime.MimeTypes;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayNameGeneration;
import org.junit.jupiter.api.DisplayNameGenerator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith({AemContextExtension.class, MockitoExtension.class})
@DisplayNameGeneration(DisplayNameGenerator.ReplaceUnderscores.class)
class PurgeCacheFormHandlerTest {

    private final AemContext context = new AemContext();

    @Mock
    private HttpClientProvider httpClientProvider;

    @Mock
    private CloseableHttpClient httpClient;

    private PurgeCacheFormHandler servlet;

    @BeforeEach
    void setUp() {
        context.registerService(HttpClientProvider.class, httpClientProvider);
        servlet = context.registerInjectActivateService(PurgeCacheFormHandler.class);
    }

    @Test
    void doPost_returns_bad_request_when_purgeKey_is_missing() throws ServletException, IOException {
        context.request().setParameterMap(Map.of("host", "https://example.com"));

        servlet.doPost(context.request(), context.response());

        assertEquals(HttpServletResponse.SC_BAD_REQUEST, context.response().getStatus());
        assertEquals(StandardCharsets.UTF_8.name(), context.response().getCharacterEncoding());
        assertTrue(context.response().getContentType().startsWith(MimeTypes.PLAIN_TEXT));
        assertEquals("Environment Purge Key and Host are required", context.response().getOutputAsString());
        verifyNoInteractions(httpClientProvider);
    }

    @Test
    void doPost_returns_bad_request_when_host_is_blank() throws ServletException, IOException {
        context.request().setParameterMap(Map.of("purgeKey", "secret-key", "host", "   "));

        servlet.doPost(context.request(), context.response());

        assertEquals(HttpServletResponse.SC_BAD_REQUEST, context.response().getStatus());
        assertEquals("Environment Purge Key and Host are required", context.response().getOutputAsString());
        verifyNoInteractions(httpClientProvider);
    }

    @Test
    void doPost_executes_purge_request_with_all_headers_and_returns_ok() throws ServletException, IOException {
        context.request().setParameterMap(Map.of(
                "purgeKey", "secret-key",
                "purgeType", "hard",
                "host", "  https://example.com/path  ",
                "surrogateKey", "key1, key2",
                "extraHeaders", new String[]{"X-Custom: value1", "Cache-Control: no-cache"}
        ));

        CloseableHttpResponse purgeResponse = mockHttpResponse(HttpServletResponse.SC_OK, null);
        when(httpClientProvider.getHttpClient()).thenReturn(httpClient);
        when(httpClient.execute(any(HttpUriRequest.class))).thenReturn(purgeResponse);

        servlet.doPost(context.request(), context.response());

        assertEquals(HttpServletResponse.SC_OK, context.response().getStatus());
        assertEquals(StandardCharsets.UTF_8.name(), context.response().getCharacterEncoding());
        assertTrue(context.response().getContentType().startsWith(MimeTypes.PLAIN_TEXT));

        ArgumentCaptor<HttpUriRequest> requestCaptor = ArgumentCaptor.forClass(HttpUriRequest.class);
        verify(httpClient).execute(requestCaptor.capture());

        HttpUriRequest executedRequest = requestCaptor.getValue();
        assertEquals("PURGE", executedRequest.getMethod());
        assertEquals(URI.create("https://example.com/path"), executedRequest.getURI());
        assertEquals("secret-key", executedRequest.getFirstHeader("X-AEM-Purge-Key").getValue());
        assertEquals("hard", executedRequest.getFirstHeader("X-AEM-Purge").getValue());
        assertEquals("key1 key2", executedRequest.getFirstHeader("Surrogate-Key").getValue());
        assertEquals("value1", executedRequest.getFirstHeader("X-Custom").getValue());
        assertEquals("no-cache", executedRequest.getFirstHeader("Cache-Control").getValue());
    }

    @Test
    void doPost_omits_optional_headers_and_defaults_purgeType_to_soft() throws ServletException, IOException {
        context.request().setParameterMap(Map.of(
                "purgeKey", "secret-key",
                "host", "https://example.com"
        ));

        CloseableHttpResponse purgeResponse = mockHttpResponse(HttpServletResponse.SC_OK, null);
        when(httpClientProvider.getHttpClient()).thenReturn(httpClient);
        when(httpClient.execute(any(HttpUriRequest.class))).thenReturn(purgeResponse);

        servlet.doPost(context.request(), context.response());

        assertEquals(HttpServletResponse.SC_OK, context.response().getStatus());

        ArgumentCaptor<HttpUriRequest> requestCaptor = ArgumentCaptor.forClass(HttpUriRequest.class);
        verify(httpClient).execute(requestCaptor.capture());

        HttpUriRequest executedRequest = requestCaptor.getValue();
        assertEquals("soft", executedRequest.getFirstHeader("X-AEM-Purge").getValue());
        Header surrogateHeader = executedRequest.getFirstHeader("Surrogate-Key");
        assertNull(surrogateHeader);
    }

    @Test
    void doPost_propagates_non_ok_status_and_body_from_purge_response() throws ServletException, IOException {
        context.request().setParameterMap(Map.of(
                "purgeKey", "secret-key",
                "host", "https://example.com"
        ));

        CloseableHttpResponse purgeResponse = mockHttpResponse(HttpServletResponse.SC_FORBIDDEN, "Invalid purge key");
        when(httpClientProvider.getHttpClient()).thenReturn(httpClient);
        when(httpClient.execute(any(HttpUriRequest.class))).thenReturn(purgeResponse);

        servlet.doPost(context.request(), context.response());

        assertEquals(HttpServletResponse.SC_FORBIDDEN, context.response().getStatus());
        assertEquals("Invalid purge key", context.response().getOutputAsString());
    }

    @Test
    void doPost_returns_internal_server_error_when_http_client_throws_exception() throws ServletException, IOException {
        context.request().setParameterMap(Map.of(
                "purgeKey", "secret-key",
                "host", "https://example.com"
        ));

        when(httpClientProvider.getHttpClient()).thenReturn(httpClient);
        when(httpClient.execute(any(HttpUriRequest.class))).thenThrow(new IOException("Connection refused"));

        servlet.doPost(context.request(), context.response());

        assertEquals(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, context.response().getStatus());
        assertEquals("Error occurred while purging cache.", context.response().getOutputAsString());
    }

    private CloseableHttpResponse mockHttpResponse(int statusCode, String body) {
        CloseableHttpResponse response = mock(CloseableHttpResponse.class);
        StatusLine statusLine = mock(StatusLine.class);
        when(statusLine.getStatusCode()).thenReturn(statusCode);
        when(response.getStatusLine()).thenReturn(statusLine);
        if (body != null) {
            when(response.getEntity()).thenReturn(new StringEntity(body, StandardCharsets.UTF_8));
        }
        return response;
    }
}
