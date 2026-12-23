package com.yourockbg.core;

import org.apache.sling.api.resource.LoginException;
import org.apache.sling.api.resource.ResourceResolver;
import org.apache.sling.api.resource.ResourceResolverFactory;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;

@Component(
        immediate = true,
        service = ResourceResolverProvider.class
)
public class ResourceResolverProvider {
    private static final Logger log = LoggerFactory.getLogger(ResourceResolverProvider.class);

    @Reference
    private ResourceResolverFactory resourceResolverFactory;

    public ResourceResolver getResourceResolver(final String service) {
        try {
            return resourceResolverFactory.getServiceResourceResolver(Map.of(ResourceResolverFactory.SUBSERVICE, service));
        } catch (LoginException e) {
            log.error("Could not get resource resolver for {}", service, e);
            throw new IllegalStateException("Could not get resource resolver for " + service, e);
        }
    }
}
