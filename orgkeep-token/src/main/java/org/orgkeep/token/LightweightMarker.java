package org.orgkeep.token;

import java.util.Map;

/**
 * The marker of a lightweight access token: {@code "lightweight": true}. Such a token carries no rights, the API must
 * introspect it to read them. An API that receives both kinds of tokens introspects only the marked ones.
 */
public final class LightweightMarker {
    /** The name of the claim. */
    public static final String CLAIM = "lightweight";

    private LightweightMarker() {
    }

    /**
     * Tells whether claims carry the marker: the boolean {@code true} only (not the string "true", not a number).
     * <p>
     * This is meant to route a bearer before it is verified (the framework modules decode the payload to call it).
     * That is safe: removing the marker from a signed token breaks its signature, and adding it to a forged token
     * sends it to Keycloak, which answers that it is not active.
     *
     * @param claims the claims, verified or not; null gives false
     */
    public static boolean isMarked(Map<String, ?> claims) {
        return claims != null && Boolean.TRUE.equals(claims.get(CLAIM));
    }
}
