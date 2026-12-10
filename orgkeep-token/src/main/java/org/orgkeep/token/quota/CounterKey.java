package org.orgkeep.token.quota;

/**
 * The key of a counter: one counter per organisation, catalog, product, feature, pool and period. {@code quota},
 * {@code limit} and {@code cycle} are not part of it: a renegotiated quota keeps its counter.
 * <p>
 * A multi-realm API adds the issuer itself (a prefix in its store): the realm is not in the key.
 *
 * @param organisation the alias of the organisation, from the verified claims
 * @param catalog      the catalog, from the code of the API
 * @param product      the product, from the code of the API
 * @param feature      the metered feature, from the code of the API; null for a simple product
 * @param pool         the pool ("/" or "/team"), from the token
 * @param period       the UTC period of the cycle of the pool ("2026-12-10", "2026-12" or "2026")
 */
public record CounterKey(String organisation, String catalog, String product, String feature, String pool,
                         String period) {

    /** The documented form: {@code acme/prod/billing/search//:2026-12-10}, or {@code acme/products/billing//:2026-12}. */
    public String display() {
        String path = organisation + "/" + catalog + "/" + product + "/" + (feature == null ? "" : feature + "/");
        return path + pool + ":" + period;
    }
}
