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

/**
 * OSGi registry component that dynamically tracks all active
 * {@link CdnPurgeKeyService} factory configurations keyed by their
 * {@code environment} property and exposes their purge keys.
 *
 * @author martinknyazyan
 */
@Component(immediate = true, service = CdnPurgeKeyServiceFactory.class)
public class CdnPurgeKeyServiceFactory {

    private static final String PN_ENVIRONMENT = "environment";

    private final Map<String, CdnPurgeKeyService> services = new ConcurrentHashMap<>();

    /**
     * Binds a {@link CdnPurgeKeyService} instance using its {@code environment}
     * service property as the lookup key if not already registered.
     *
     * @param purgeKeyService the service instance to bind
     * @param properties      the OSGi service properties containing {@code environment}
     */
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

    /**
     * Unbinds the {@link CdnPurgeKeyService} registered for the {@code environment}
     * specified in the service properties.
     *
     * @param purgeKeyService the service instance being unbound
     * @param properties      the OSGi service properties containing {@code environment}
     */
    protected void unbindPurgeKeyService(final CdnPurgeKeyService purgeKeyService, final Map<String, Object> properties) {
        final String environment = PropertiesUtil.toString(properties.get(PN_ENVIRONMENT), StringUtils.EMPTY);
        services.remove(environment);
    }

    /**
     * Returns a map of currently available environment identifiers to their
     * configured CDN purge keys.
     *
     * @return a map of {@code environment -> purgeKey} for all bound services
     */
    public Map<String, String> getAvailablePurgeKeys() {
        return services.keySet()
                .stream()
                .collect(Collectors.toMap(k -> k, k -> services.get(k).getPurgeKey()));
    }
}
