package com.yourockbg.core;

import org.apache.commons.io.IOUtils;
import org.apache.http.client.config.RequestConfig;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClientBuilder;
import org.apache.http.impl.conn.PoolingHttpClientConnectionManager;
import org.osgi.service.component.annotations.Activate;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Deactivate;

import java.util.concurrent.TimeUnit;

@Component(service = HttpClientProvider.class)
public class HttpClientProvider {
    private final CloseableHttpClient httpClient;

    @Activate
    public HttpClientProvider() {
        final PoolingHttpClientConnectionManager connectionManager = new PoolingHttpClientConnectionManager();
        connectionManager.setMaxTotal(10);
        connectionManager.setDefaultMaxPerRoute(3);
        final RequestConfig requestConfig = RequestConfig.custom()
                .setConnectionRequestTimeout(10000)
                .setConnectTimeout(5000)
                .setSocketTimeout(10000)
                .build();
        final var builder = HttpClientBuilder.create()
                .setDefaultRequestConfig(requestConfig)
                .setConnectionTimeToLive(300, TimeUnit.SECONDS)
                .setConnectionManager(connectionManager);
        builder.disableCookieManagement();
        this.httpClient = builder.build();
    }

    @Deactivate
    protected void deactivate() {
        IOUtils.closeQuietly(httpClient);
    }

    public CloseableHttpClient getHttpClient() {
        return httpClient;
    }
}
