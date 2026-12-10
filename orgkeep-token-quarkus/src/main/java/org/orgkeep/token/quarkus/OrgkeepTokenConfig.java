package org.orgkeep.token.quarkus;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;
import io.smallrye.config.WithName;
import org.orgkeep.token.quota.SkippedPools;

/**
 * The settings of the integration, {@code orgkeep.token.*}.
 */
@ConfigMapping(prefix = "orgkeep.token")
public interface OrgkeepTokenConfig {
    /** The catalog of the API: its rights are in {@code resource_access.<catalog>}. */
    String catalog();

    /** The name of the OIDC tenant that introspects the lightweight tokens ({@code quarkus.oidc.<name>.*}). */
    @WithDefault("lightweight")
    String lightweightTenant();

    /**
     * The resolver of the tenants. {@code enabled} is a build property: the resolver is a bean only when it is
     * {@code true} at build time. It is declared here so that the mapping knows the name.
     */
    @WithName("lightweight-tenant-resolver")
    TenantResolver tenantResolver();

    /** How the quotas are counted. */
    Quota quota();

    interface TenantResolver {
        @WithDefault("false")
        boolean enabled();
    }

    interface Quota {
        /** What to do with a pool the library cannot read: {@code ignore} (WARN) or {@code refuse}. */
        @WithDefault("ignore")
        SkippedPools skippedPools();
    }
}
