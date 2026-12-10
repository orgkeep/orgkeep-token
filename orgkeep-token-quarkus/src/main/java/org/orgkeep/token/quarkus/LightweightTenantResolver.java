package org.orgkeep.token.quarkus;

import io.quarkus.arc.properties.IfBuildProperty;
import io.quarkus.oidc.TenantResolver;
import io.vertx.ext.web.RoutingContext;
import jakarta.enterprise.context.ApplicationScoped;

/**
 * Chooses the OIDC tenant of each request, token by token: the tenant {@code orgkeep.token.lightweight-tenant}, which
 * always introspects, for a token marked {@code "lightweight": true}; the default tenant, which verifies the JWT
 * offline, for every other token. A marked token never reaches the default tenant.
 * <p>
 * Off unless {@code orgkeep.token.lightweight-tenant-resolver.enabled=true} (a build property): an application may have
 * its own {@code TenantResolver}, and calls {@link QuarkusLightweight#isMarked(String)} from it.
 */
@ApplicationScoped
@IfBuildProperty(name = "orgkeep.token.lightweight-tenant-resolver.enabled", stringValue = "true")
public class LightweightTenantResolver implements TenantResolver {
    private static final String BEARER = "Bearer ";

    private final OrgkeepTokenConfig config;

    public LightweightTenantResolver(OrgkeepTokenConfig config) {
        this.config = config;
    }

    @Override
    public String resolve(RoutingContext context) {
        String header = context.request().getHeader("Authorization");
        if (header == null || !header.startsWith(BEARER)) {
            return null;
        }
        return QuarkusLightweight.isMarked(header.substring(BEARER.length()).trim()) ? config.lightweightTenant() : null;
    }
}
