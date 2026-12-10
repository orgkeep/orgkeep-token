package org.orgkeep.token.spring;

import org.orgkeep.token.OrgkeepToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.BearerTokenAuthentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.net.URI;
import java.net.URL;
import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

/** The bridge between the authentication of Spring Security and {@link OrgkeepToken}. */
public final class SpringOrgkeepTokens {
    private SpringOrgkeepTokens() {
    }

    /**
     * The token of an authenticated call: the claims of a {@link JwtAuthenticationToken} (full token) or the
     * attributes of a {@link BearerTokenAuthentication} (introspected token).
     *
     * @throws IllegalArgumentException the authentication does not come from a bearer token
     */
    public static OrgkeepToken from(Authentication authentication) {
        Map<String, Object> attributes;
        if (authentication instanceof JwtAuthenticationToken jwt) {
            attributes = jwt.getTokenAttributes();
        } else if (authentication instanceof BearerTokenAuthentication bearer) {
            attributes = bearer.getTokenAttributes();
        } else {
            throw new IllegalArgumentException("Not a bearer token authentication: "
                    + (authentication == null ? "null" : authentication.getClass().getName()));
        }
        return OrgkeepToken.of(plain(attributes));
    }

    /**
     * Spring Security turns the dates of a token into {@link Instant} and the URLs into {@link URL}: back to what the
     * token holds (epoch seconds, strings), so that the claims are the same as with the other frameworks.
     */
    private static Map<String, Object> plain(Map<String, Object> attributes) {
        Map<String, Object> claims = new LinkedHashMap<>();
        attributes.forEach((name, value) -> claims.put(name, plainValue(value)));
        return claims;
    }

    private static Object plainValue(Object value) {
        if (value instanceof Instant instant) {
            return instant.getEpochSecond();
        }
        if (value instanceof URL || value instanceof URI) {
            return value.toString();
        }
        if (value instanceof Map<?, ?> map) {
            Map<Object, Object> copy = new LinkedHashMap<>();
            map.forEach((key, entry) -> copy.put(key, plainValue(entry)));
            return copy;
        }
        if (value instanceof Collection<?> collection) {
            return collection.stream().map(SpringOrgkeepTokens::plainValue).toList();
        }
        return value;
    }

    /** True if the token was verified by introspection (a lightweight token), false if offline (a full token). */
    public static boolean introspected(Authentication authentication) {
        return authentication instanceof BearerTokenAuthentication;
    }
}
