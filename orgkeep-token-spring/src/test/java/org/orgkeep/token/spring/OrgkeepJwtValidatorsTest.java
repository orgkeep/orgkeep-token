package org.orgkeep.token.spring;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class OrgkeepJwtValidatorsTest {

    private static Jwt jwt(Map<String, Object> claims) {
        Jwt.Builder builder = Jwt.withTokenValue("t").header("alg", "RS256")
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60));
        claims.forEach(builder::claim);
        return builder.build();
    }

    @Test
    void audienceWithTheCatalogIsAccepted() {
        assertThat(OrgkeepJwtValidators.audience("prod").validate(jwt(Map.of("aud", java.util.List.of("prod", "x")))).hasErrors())
                .isFalse();
    }

    @Test
    void audienceWithoutTheCatalogOrWithoutAudienceIsRefused() {
        assertThat(OrgkeepJwtValidators.audience("prod").validate(jwt(Map.of("aud", java.util.List.of("sandbox")))).hasErrors())
                .isTrue();
        assertThat(OrgkeepJwtValidators.audience("prod").validate(jwt(Map.of("sub", "x"))).hasErrors()).isTrue();
    }

    @Test
    void markedTokenIsRefusedAsInvalidToken() {
        OAuth2TokenValidatorResult result = OrgkeepJwtValidators.notLightweight()
                .validate(jwt(Map.of("lightweight", true)));
        assertThat(result.getErrors()).extracting(OAuth2Error::getErrorCode).containsExactly("invalid_token");
        assertThat(result.getErrors()).extracting(OAuth2Error::getDescription).containsExactly("token must be introspected");
    }

    @Test
    void unmarkedTokenPassesAndForCatalogCombinesAll() {
        assertThat(OrgkeepJwtValidators.notLightweight().validate(jwt(Map.of("sub", "x"))).hasErrors()).isFalse();
        var validator = OrgkeepJwtValidators.forCatalog("http://iss", "prod");
        assertThat(validator.validate(jwt(Map.of("iss", "http://iss", "aud", java.util.List.of("prod")))).hasErrors()).isFalse();
        assertThat(validator.validate(jwt(Map.of("iss", "http://other", "aud", java.util.List.of("prod")))).hasErrors()).isTrue();
        assertThat(validator.validate(jwt(Map.of("iss", "http://iss", "aud", java.util.List.of("prod"), "lightweight", true)))
                .hasErrors()).isTrue();
    }
}
