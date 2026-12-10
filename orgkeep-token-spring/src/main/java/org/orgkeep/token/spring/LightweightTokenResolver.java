package org.orgkeep.token.spring;

import com.nimbusds.jwt.JWTParser;
import jakarta.servlet.http.HttpServletRequest;
import org.orgkeep.token.LightweightMarker;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationManagerResolver;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;

/**
 * Full and lightweight tokens on the same API, chosen token by token: a token marked {@code "lightweight": true} is
 * verified by introspection, any other one offline, as a JWT (a full token costs no call to Keycloak).
 * <p>
 * The marker is read before the token is verified, which is safe because both ways verify it: removing the marker of a
 * lightweight token breaks its signature (the JWT way refuses it), adding it to a forged token sends it to Keycloak,
 * which answers "active": false. And the JWT way refuses a marked token anyway ({@link OrgkeepJwtValidators#notLightweight()}).
 */
public class LightweightTokenResolver implements AuthenticationManagerResolver<HttpServletRequest> {
    private final DefaultBearerTokenResolver bearer = new DefaultBearerTokenResolver();
    private final AuthenticationManager introspection;
    private final AuthenticationManager jwt;

    public LightweightTokenResolver(AuthenticationManager introspection, AuthenticationManager jwt) {
        this.introspection = introspection;
        this.jwt = jwt;
    }

    @Override
    public AuthenticationManager resolve(HttpServletRequest request) {
        return isLightweight(bearerOf(request)) ? introspection : jwt;
    }

    private String bearerOf(HttpServletRequest request) {
        try {
            return bearer.resolve(request);
        } catch (OAuth2AuthenticationException e) {
            // a malformed header: the JWT way, whose filter answers the 401
            return null;
        }
    }

    /** The marker, read without verifying the token (see the class comment). Not a JWT: the JWT way refuses it. */
    private static boolean isLightweight(String token) {
        if (token == null) {
            return false;
        }
        try {
            // an encrypted token (JWE) has no readable claims: not marked, the JWT way refuses it
            var claims = JWTParser.parse(token).getJWTClaimsSet();
            return claims != null && LightweightMarker.isMarked(claims.getClaims());
        } catch (java.text.ParseException e) {
            return false;
        }
    }
}
