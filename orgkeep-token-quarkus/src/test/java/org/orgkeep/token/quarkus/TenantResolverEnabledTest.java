package org.orgkeep.token.quarkus;

import io.quarkus.oidc.TenantResolver;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** The build property of the test application is on: the resolver of the library is a bean. */
@QuarkusTest
class TenantResolverEnabledTest {
    @Inject
    Instance<TenantResolver> resolvers;

    @Test
    void theLightweightTenantResolverIsRegistered() {
        assertThat(resolvers.isResolvable()).isTrue();
        assertThat(resolvers.get()).isInstanceOf(LightweightTenantResolver.class);
    }
}
