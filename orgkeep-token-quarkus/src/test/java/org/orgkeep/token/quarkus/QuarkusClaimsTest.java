package org.orgkeep.token.quarkus;

import io.quarkus.security.identity.SecurityIdentity;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Plain unit tests: no Quarkus context. */
class QuarkusClaimsTest {

    @Test
    void jwtClaimsAreConvertedToPlainJava() {
        SecurityIdentity identity = Identities.jwt("{\"organization\":[\"acme\"],\"n\":3,\"ok\":true,\"none\":null,"
                + "\"list\":[\"a\",{\"b\":1}],\"prod\":{\"billing\":{\"pools\":[{\"quota\":10}]}}}");

        Map<String, Object> claims = QuarkusClaims.of(identity);

        assertThat(claims).containsKey("organization").containsEntry("ok", true).containsKey("none");
        assertThat(claims.get("n")).isEqualTo(new BigDecimal(3));
        assertThat(claims.get("list")).isEqualTo(List.of("a", Map.of("b", new BigDecimal(1))));
        assertThat(claims.get("prod")).isInstanceOf(Map.class);
        assertThat(QuarkusClaims.introspected(identity)).isFalse();
    }

    @Test
    void introspectionAnswerIsPreferredOverTheJwt() {
        SecurityIdentity identity = Identities.introspected("{\"active\":true,\"organization\":[\"acme\"]}");

        assertThat(QuarkusClaims.of(identity)).containsKey("organization").containsEntry("active", true);
        assertThat(QuarkusClaims.introspected(identity)).isTrue();
    }

    @Test
    void identityWithoutTokenHasNoClaims() {
        SecurityIdentity identity = io.quarkus.security.runtime.QuarkusSecurityIdentity.builder()
                .setPrincipal(() -> "bob").build();

        assertThat(QuarkusClaims.of(identity)).isEmpty();
    }
}
