package org.orgkeep.token;

import org.orgkeep.token.quota.PoolReading;

import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * What a token gives on one catalog: its roles (the access role of the simple products, the features, the catalog
 * roles), the pools of its quotas and the parameters of its products. Obtained with
 * {@link OrgkeepToken#catalog(String)}. Immutable.
 */
public final class CatalogAccess {
    private final String name;
    private final Map<String, Object> claims;
    private final Set<String> roles;

    CatalogAccess(String name, Map<String, Object> claims) {
        this.name = name;
        this.claims = claims;
        this.roles = readRoles(name, claims);
    }

    private static Set<String> readRoles(String catalog, Map<String, Object> claims) {
        Set<String> roles = new TreeSet<>();
        if (claims.get("resource_access") instanceof Map<?, ?> access
                && access.get(catalog) instanceof Map<?, ?> entry
                && entry.get("roles") instanceof Iterable<?> list) {
            for (Object role : list) {
                if (role instanceof String text) {
                    roles.add(text);
                }
            }
        }
        return Collections.unmodifiableSet(roles);
    }

    /** The catalog. */
    public String name() {
        return name;
    }

    /** The roles of the token on this catalog, sorted ({@code resource_access.<catalog>.roles}). */
    public Set<String> roles() {
        return roles;
    }

    /** Tells whether the token has this role on the catalog (a feature, an access role or a catalog role). */
    public boolean hasRole(String role) {
        return roles.contains(role);
    }

    /**
     * Tells whether the token has a feature.
     *
     * @param productColonFeature for example {@code billing:search}
     * @throws IllegalArgumentException if it is not written product:feature with two slugs
     */
    public boolean hasFeature(String productColonFeature) {
        return hasRole(Feature.parse(productColonFeature).role());
    }

    /**
     * Tells whether the token has a feature.
     *
     * @throws IllegalArgumentException if a name is not a slug
     */
    public boolean hasFeature(String product, String feature) {
        return hasRole(new Feature(product, feature).role());
    }

    /**
     * Tells whether the token has the access role of a simple product.
     *
     * @throws IllegalArgumentException if the product is not a slug
     */
    public boolean hasProduct(String product) {
        return hasRole(Slugs.require("product", product));
    }

    /**
     * The pools of a simple product: the claim {@code <catalog>.<product>}. Empty when the claim has none.
     *
     * @throws IllegalArgumentException if the product is not a slug
     */
    public PoolReading pools(String product) {
        return PoolReading.read(claims.get(name + "." + Slugs.require("product", product)));
    }

    /**
     * The pools of a metered feature: the claim {@code <catalog>.<product>.<feature>}. Empty when the claim has none.
     *
     * @throws IllegalArgumentException if a name is not a slug
     */
    public PoolReading pools(String product, String feature) {
        Slugs.require("product", product);
        Slugs.require("feature", feature);
        return PoolReading.read(claims.get(name + "." + product + "." + feature));
    }

    /**
     * The parameters of a product: {@code params} of the claim {@code <catalog>.<product>}; empty when absent or not an
     * object.
     *
     * @throws IllegalArgumentException if the product is not a slug
     */
    @SuppressWarnings("unchecked")
    public Map<String, Object> params(String product) {
        if (claims.get(name + "." + Slugs.require("product", product)) instanceof Map<?, ?> claim
                && claim.get("params") instanceof Map<?, ?> params) {
            return (Map<String, Object>) params;
        }
        return Map.of();
    }

    /**
     * One parameter of a product.
     *
     * @throws IllegalArgumentException if the product is not a slug
     */
    public Optional<Object> param(String product, String name) {
        return Optional.ofNullable(params(product).get(name));
    }
}
