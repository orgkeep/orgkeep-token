package org.orgkeep.token;

/**
 * A feature of a product, as written in the roles of a catalog: {@code billing:search}.
 *
 * @param product the product (a slug)
 * @param name    the feature (a slug)
 */
public record Feature(String product, String name) {

    /**
     * @throws IllegalArgumentException if the product or the feature is not a slug
     */
    public Feature {
        Slugs.require("product", product);
        Slugs.require("feature", name);
    }

    /**
     * Reads {@code product:feature}, splitting on the first colon.
     *
     * @throws IllegalArgumentException if there is no colon or a part is not a slug
     */
    public static Feature parse(String productColonFeature) {
        if (productColonFeature == null) {
            throw new IllegalArgumentException("The feature must be written product:feature: null");
        }
        int colon = productColonFeature.indexOf(':');
        if (colon < 0) {
            throw new IllegalArgumentException("The feature must be written product:feature: " + productColonFeature);
        }
        return new Feature(productColonFeature.substring(0, colon), productColonFeature.substring(colon + 1));
    }

    /** The role that gives the feature: {@code product:feature}. */
    public String role() {
        return product + ":" + name;
    }
}
