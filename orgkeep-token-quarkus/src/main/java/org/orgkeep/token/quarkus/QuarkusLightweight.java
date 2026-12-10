package org.orgkeep.token.quarkus;

import io.vertx.core.json.JsonObject;
import org.orgkeep.token.LightweightMarker;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * For an application with its own {@code TenantResolver}: tells whether a bearer is marked lightweight.
 * <p>
 * The marker is read <b>before</b> the token is verified. That is safe because both tenants verify it: removing the
 * marker breaks the signature; adding it to a forged token sends it to Keycloak, which answers that it is not active.
 */
public final class QuarkusLightweight {
    private QuarkusLightweight() {
    }

    /** True when the payload of the JWT has {@code "lightweight": true}; false for anything else, malformed included. */
    public static boolean isMarked(String bearer) {
        if (bearer == null) {
            return false;
        }
        String[] parts = bearer.split("\\.");
        if (parts.length < 2) {
            return false;
        }
        try {
            String payload = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
            return LightweightMarker.isMarked(new JsonObject(payload).getMap());
        } catch (RuntimeException e) {
            // not base64, not JSON: the default tenant refuses it
            return false;
        }
    }
}
