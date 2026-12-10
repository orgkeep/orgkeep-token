package org.orgkeep.token.quarkus;

import io.quarkus.test.junit.QuarkusTestProfile;

import java.util.Map;

/** Switches the build property off, for an application that has its own TenantResolver. */
public class TenantResolverDisabledProfile implements QuarkusTestProfile {
    @Override
    public Map<String, String> getConfigOverrides() {
        return Map.of("orgkeep.token.lightweight-tenant-resolver.enabled", "false");
    }
}
