package org.orgkeep.token;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The claims of an Orgkeep token, read leniently. Immutable and thread-safe.
 * <p>
 * The input is the claims <em>already verified</em> by the framework (a JWT decoded and checked, or an introspection
 * answer), as plain Java: a {@code Map} whose values are {@code Map}, {@code Collection}, {@code CharSequence},
 * {@code Number}, {@code Boolean} or null. Any other type is treated like a missing value. The library never parses a
 * raw token: it cannot read unverified claims by mistake.
 * <p>
 * Data of the token is read leniently and never throws. The names the code gives (catalog, product, feature) are
 * checked strictly: see {@link Slugs}.
 */
public final class OrgkeepToken {
    private final Map<String, Object> claims;

    private OrgkeepToken(Map<String, Object> claims) {
        this.claims = claims;
    }

    /**
     * @param claims the verified claims; null gives a token with no claim
     */
    public static OrgkeepToken of(Map<String, ?> claims) {
        return new OrgkeepToken(Values.normaliseMap(claims));
    }

    /** All the claims, as an unmodifiable view (to display them). */
    public Map<String, Object> claims() {
        return claims;
    }

    /** The organisation: the first alias of the native claim {@code organization}, when it is a list of strings. */
    public Optional<String> organisation() {
        if (claims.get("organization") instanceof List<?> aliases && !aliases.isEmpty()
                && aliases.get(0) instanceof String alias) {
            return Optional.of(alias);
        }
        return Optional.empty();
    }

    /** The account: the native claim {@code sub}. */
    public Optional<String> subject() {
        return string("sub");
    }

    /** The account id of the member, from the claim {@code account_id}. */
    public Optional<String> accountId() {
        return string("account_id");
    }

    /** The integrator attributes of the organisation: the object {@code org}, string values only. */
    public Map<String, String> orgAttributes() {
        Map<String, String> attributes = new LinkedHashMap<>();
        if (claims.get("org") instanceof Map<?, ?> org) {
            for (Map.Entry<?, ?> entry : org.entrySet()) {
                if (entry.getValue() instanceof String value) {
                    attributes.put((String) entry.getKey(), value);
                }
            }
        }
        return Collections.unmodifiableMap(attributes);
    }

    /** One integrator attribute of the organisation. */
    public Optional<String> orgAttribute(String key) {
        return Optional.ofNullable(orgAttributes().get(key));
    }

    /** Tells whether the token carries the lightweight marker (see {@link LightweightMarker}). */
    public boolean isLightweight() {
        return LightweightMarker.isMarked(claims);
    }

    /**
     * The rights and quotas of one catalog.
     *
     * @param catalog the catalog of the API (a slug)
     * @throws IllegalArgumentException if it is not a slug
     */
    public CatalogAccess catalog(String catalog) {
        return new CatalogAccess(Slugs.require("catalog", catalog), claims);
    }

    private Optional<String> string(String name) {
        return claims.get(name) instanceof String value ? Optional.of(value) : Optional.empty();
    }
}
