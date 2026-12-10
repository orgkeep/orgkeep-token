package org.orgkeep.token.quarkus;

import io.quarkus.oidc.TenantResolver;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** With the build property off, the library registers no TenantResolver (the application brings its own). */
@QuarkusTest
@TestProfile(TenantResolverDisabledProfile.class)
class TenantResolverDisabledTest {
    @Inject
    Instance<TenantResolver> resolvers;

    @Test
    void noTenantResolverIsRegistered() {
        assertThat(resolvers.isUnsatisfied()).isTrue();
    }
}
