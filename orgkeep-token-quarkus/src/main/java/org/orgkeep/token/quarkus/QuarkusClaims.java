package org.orgkeep.token.quarkus;

import io.quarkus.oidc.TokenIntrospection;
import io.quarkus.oidc.runtime.OidcUtils;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.json.JsonArray;
import jakarta.json.JsonNumber;
import jakarta.json.JsonObject;
import jakarta.json.JsonString;
import jakarta.json.JsonValue;
import org.eclipse.microprofile.jwt.JsonWebToken;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The claims of the token of an identity, as plain Java (Map, List, String, Number, Boolean).
 * <p>
 * After an introspection the claims are the answer of the introspection and never those of the JWT: the principal is
 * then the lightweight token itself, whose own claims are empty.
 */
public final class QuarkusClaims {
    private QuarkusClaims() {
    }

    /** The claims of the identity: the introspection answer when there is one, else those of the JWT principal. */
    public static Map<String, Object> of(SecurityIdentity identity) {
        if (identity.getAttribute(OidcUtils.INTROSPECTION_ATTRIBUTE) instanceof TokenIntrospection introspection) {
            return asMap(introspection.getJsonObject());
        }
        if (identity.getPrincipal() instanceof JsonWebToken jwt) {
            Map<String, Object> claims = new LinkedHashMap<>();
            for (String name : jwt.getClaimNames()) {
                claims.put(name, toJava(jwt.getClaim(name)));
            }
            return claims;
        }
        return Map.of();
    }

    /** True if the token of the identity was verified by an introspection (a lightweight token). */
    public static boolean introspected(SecurityIdentity identity) {
        return identity.getAttribute(OidcUtils.INTROSPECTION_ATTRIBUTE) instanceof TokenIntrospection;
    }

    private static Map<String, Object> asMap(JsonObject json) {
        Map<String, Object> map = new LinkedHashMap<>();
        json.forEach((name, value) -> map.put(name, toJava(value)));
        return map;
    }

    /** Deep conversion of jakarta JSON values to Map, List, String, Number and Boolean. */
    static Object toJava(Object value) {
        if (value instanceof JsonValue json) {
            return switch (json.getValueType()) {
                case OBJECT -> asMap((JsonObject) json);
                case ARRAY -> ((JsonArray) json).stream().map(QuarkusClaims::toJava).toList();
                case STRING -> ((JsonString) json).getString();
                case NUMBER -> ((JsonNumber) json).bigDecimalValue();
                case TRUE -> Boolean.TRUE;
                case FALSE -> Boolean.FALSE;
                case NULL -> null;
            };
        }
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> converted = new LinkedHashMap<>();
            map.forEach((name, item) -> converted.put(String.valueOf(name), toJava(item)));
            return converted;
        }
        if (value instanceof Collection<?> collection) {
            return collection.stream().map(QuarkusClaims::toJava).toList();
        }
        return value;
    }
}
