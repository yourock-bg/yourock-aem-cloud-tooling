package com.yourockbg.core.cdn;

import org.apache.commons.lang3.StringUtils;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.jackrabbit.oak.commons.PropertiesUtil;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;
import org.osgi.service.component.annotations.ReferenceCardinality;
import org.osgi.service.component.annotations.ReferencePolicy;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Component(immediate = true, service = CdnPurgeKeyServiceFactory.class)
public class CdnPurgeKeyServiceFactory {

    private static final String PN_ENVIRONMENT = "environment";

    private final Map<String, CdnPurgeKeyService> services = new ConcurrentHashMap<>();

    @Reference(
            service = CdnPurgeKeyService.class,
            bind = "bindPurgeKeyService",
            unbind = "unbindPurgeKeyService",
            cardinality = ReferenceCardinality.MULTIPLE,
            policy = ReferencePolicy.DYNAMIC
    )
    protected void bindPurgeKeyService(final CdnPurgeKeyService purgeKeyService, final Map<String, Object> properties) {
        final String environment = PropertiesUtil.toString(properties.get(PN_ENVIRONMENT), StringUtils.EMPTY);
        services.computeIfAbsent(environment, k -> purgeKeyService);
    }

    protected void unbindPurgeKeyService(final CdnPurgeKeyService purgeKeyService, final Map<String, Object> properties) {
        final String environment = PropertiesUtil.toString(properties.get(PN_ENVIRONMENT), StringUtils.EMPTY);
        services.remove(environment);
    }

    public Map<String, String> getAvailablePurgeKeys() {
        return services.keySet()
                .stream()
                .collect(Collectors.toMap(k -> k, k -> services.get(k).getPurgeKey()));
    }
}
