package com.yourockbg.core.cdn;

import org.apache.commons.lang3.StringUtils;
import org.osgi.service.component.annotations.Activate;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.ConfigurationPolicy;
import org.osgi.service.metatype.annotations.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Component(
        service = CdnPurgeKeyService.class,
        immediate = true,
        configurationPolicy = ConfigurationPolicy.REQUIRE
)
@Designate(
        ocd = CdnPurgeKeyService.CdnPurgeKeyConfig.class,
        factory = true
)
public class CdnPurgeKeyService {
    private static final Logger log = LoggerFactory.getLogger(CdnPurgeKeyService.class);

    private final String env;
    private final String purgeKey;

    @ObjectClassDefinition(
            name = "CDN Purge Key Configuration",
            description = "Configuration to hold environment specific CDN Purge Keys"
    )
    public @interface CdnPurgeKeyConfig {
        @AttributeDefinition(
                name = "Environment",
                description = "The environment to use the purge key for.",
                options = {
                        @Option(value = "rde", label = "RDE"),
                        @Option(value = "dev", label = "Development"),
                        @Option(value = "stage", label = "Stage"),
                        @Option(value = "prod", label = "Production")
                })
        String environment();

        @AttributeDefinition(
                name = "Purge Key",
                description = "The purge key to be used for the environment specified above. Make sure to add purge key as a secret variable in OSGi configuration.",
                type = AttributeType.PASSWORD)
        String purgeKey();
    }

    @Activate
    public CdnPurgeKeyService(final CdnPurgeKeyConfig config) {
        final String environment = config.environment();
        final String purgedKey = config.purgeKey();
        if (StringUtils.isAnyBlank(environment, purgedKey)) {
            log.warn("Properties [environment] and [purgeKey] can't be null or empty");
            throw new IllegalStateException("Properties [environment] and [purgeKey] can't be null or empty.");
        }
        this.env = environment;
        this.purgeKey = purgedKey;
        if (log.isDebugEnabled()) {
            log.debug("Successfully activated CDN Purge Key Configuration for env: {}", environment);
        }
    }

    public String getPurgeKey() {
        return purgeKey;
    }

    public String getEnv() {
        return env;
    }
}
