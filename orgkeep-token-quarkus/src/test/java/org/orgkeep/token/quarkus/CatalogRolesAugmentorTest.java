package org.orgkeep.token.quarkus;

import io.quarkus.security.AuthenticationFailedException;
import io.quarkus.security.identity.SecurityIdentity;
import io.quarkus.security.runtime.QuarkusSecurityIdentity;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.orgkeep.token.OrgkeepToken;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Plain unit tests: the augmentor is built by hand, no Quarkus context. */
class CatalogRolesAugmentorTest {
    private final OrgkeepTokenConfig config = Mockito.mock(OrgkeepTokenConfig.class);
    private final CatalogRolesAugmentor augmentor;

    CatalogRolesAugmentorTest() {
        Mockito.when(config.catalog()).thenReturn("prod");
        augmentor = new CatalogRolesAugmentor(config);
    }

    private SecurityIdentity augment(SecurityIdentity identity) {
        return augmentor.augment(identity, null).await().indefinitely();
    }

    @Test
    void jwtIdentityGetsTheRolesOfTheCatalogOnly() {
        SecurityIdentity after = augment(Identities.jwt(Identities.ROLES + ",\"organization\":[\"acme\"]}"));

        assertThat(after.getRoles()).containsExactlyInAnyOrder("billing", "billing:search");
        OrgkeepToken token = after.getAttribute(CatalogRolesAugmentor.TOKEN_ATTRIBUTE);
        assertThat(token.organisation()).contains("acme");
    }

    @Test
    void introspectedIdentityGetsTheRolesFromTheAnswer() {
        SecurityIdentity after = augment(Identities.introspected(
                Identities.ROLES + ",\"active\":true,\"lightweight\":true}"));

        assertThat(after.getRoles()).containsExactlyInAnyOrder("billing", "billing:search");
        assertThat(after.hasRole("nope")).isFalse();
    }

    @Test
    void anonymousIdentityIsUntouched() {
        SecurityIdentity anonymous = QuarkusSecurityIdentity.builder().setAnonymous(true).build();

        assertThat(augment(anonymous)).isSameAs(anonymous);
    }

    @Test
    void identityWithoutClaimsIsUntouched() {
        SecurityIdentity identity = QuarkusSecurityIdentity.builder().setPrincipal(() -> "bob").addRole("x").build();

        assertThat(augment(identity)).isSameAs(identity);
    }

    @Test
    void jwtCarryingTheLightweightMarkerIsRefused() {
        SecurityIdentity marked = Identities.jwt("{\"lightweight\":true}");

        assertThatThrownBy(() -> augment(marked)).isInstanceOf(AuthenticationFailedException.class);
    }
}
