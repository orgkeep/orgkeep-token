package org.orgkeep.token.spring;

import org.junit.jupiter.api.Test;
import org.orgkeep.token.OrgkeepToken;
import org.springframework.security.oauth2.core.OAuth2AuthenticatedPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.BearerTokenAuthentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.DefaultOAuth2AuthenticatedPrincipal;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;

import java.net.URI;
import java.net.URL;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SpringOrgkeepTokensTest {
    private static final Instant EXP = Instant.ofEpochSecond(1_900_000_000L);

    @Test
    void aJwtKeepsEpochSecondsAndStringsLikeTheOtherFrameworks() {
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "RS256")
                .claim("iss", "http://localhost:8280/realms/demo")
                .claim("sub", "paul").claim("exp", EXP).claim("iat", EXP.minusSeconds(60)).claim("nbf", EXP.minusSeconds(60))
                .claim("organization", List.of("acme")).build();

        OrgkeepToken token = SpringOrgkeepTokens.from(new JwtAuthenticationToken(jwt));

        assertThat(token.claims()).containsEntry("exp", 1_900_000_000L).containsEntry("iat", 1_899_999_940L)
                .containsEntry("nbf", 1_899_999_940L).containsEntry("iss", "http://localhost:8280/realms/demo");
    }

    @Test
    void anIntrospectionAnswerWithInstantsAndUrlsIsPlainToo() throws Exception {
        OAuth2AuthenticatedPrincipal principal = new DefaultOAuth2AuthenticatedPrincipal("paul", Map.of(
                "exp", EXP, "iat", EXP, "iss", new URL("http://localhost:8280/realms/demo"),
                "other", URI.create("http://x/y"), "nested", Map.of("at", EXP)), List.of());
        OAuth2AccessToken access = new OAuth2AccessToken(OAuth2AccessToken.TokenType.BEARER, "t", EXP.minusSeconds(5), EXP);

        OrgkeepToken token = SpringOrgkeepTokens.from(new BearerTokenAuthentication(principal, access, List.of()));

        assertThat(token.claims()).containsEntry("exp", 1_900_000_000L).containsEntry("iat", 1_900_000_000L)
                .containsEntry("iss", "http://localhost:8280/realms/demo").containsEntry("other", "http://x/y");
        assertThat(token.claims().get("nested")).isEqualTo(Map.of("at", 1_900_000_000L));
    }

    @Test
    void anotherAuthenticationIsRefused() {
        assertThatThrownBy(() -> SpringOrgkeepTokens.from(new AnonymousAuthenticationToken("k", "anon",
                AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")))).isInstanceOf(IllegalArgumentException.class);
    }
}
