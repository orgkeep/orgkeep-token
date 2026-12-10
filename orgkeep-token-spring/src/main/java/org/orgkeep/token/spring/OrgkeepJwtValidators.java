package org.orgkeep.token.spring;

import org.orgkeep.token.LightweightMarker;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtValidators;

import java.util.List;

/** The validators of the JWT path (the offline verification of a full token). */
public final class OrgkeepJwtValidators {
    private static final String INVALID_TOKEN = "invalid_token";

    private OrgkeepJwtValidators() {
    }

    /** The audience contains the catalog: a token that does not carry the catalog (not asked for, or no right in it) is refused. */
    public static OAuth2TokenValidator<Jwt> audience(String catalog) {
        return jwt -> {
            List<String> audience = jwt.getAudience();
            if (audience != null && audience.contains(catalog)) {
                return OAuth2TokenValidatorResult.success();
            }
            return OAuth2TokenValidatorResult.failure(new OAuth2Error(INVALID_TOKEN,
                    "The aud claim does not contain the catalog " + catalog, null));
        };
    }

    /**
     * A token marked {@code "lightweight": true} is refused: its claims are empty, it is only valid once introspected,
     * so it can never be accepted on its own claims.
     */
    public static OAuth2TokenValidator<Jwt> notLightweight() {
        return jwt -> LightweightMarker.isMarked(jwt.getClaims())
                ? OAuth2TokenValidatorResult.failure(new OAuth2Error(INVALID_TOKEN, "token must be introspected", null))
                : OAuth2TokenValidatorResult.success();
    }

    /** The default validators of Spring (expiry, not before, and the issuer if given), the audience and the marker. */
    public static OAuth2TokenValidator<Jwt> forCatalog(String issuer, String catalog) {
        OAuth2TokenValidator<Jwt> defaults = issuer == null || issuer.isBlank()
                ? JwtValidators.createDefault()
                : JwtValidators.createDefaultWithIssuer(issuer);
        return new DelegatingOAuth2TokenValidator<>(defaults, audience(catalog), notLightweight());
    }
}
