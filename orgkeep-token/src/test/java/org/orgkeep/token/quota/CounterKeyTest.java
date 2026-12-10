package org.orgkeep.token.quota;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CounterKeyTest {

    @Test
    void displayOfAFeatureAndOfASimpleProduct() {
        assertEquals("acme/prod/billing/search//:2026-12-10",
                new CounterKey("acme", "prod", "billing", "search", "/", "2026-12-10").display());
        assertEquals("acme/prod/billing/search//sales:2026-12-10",
                new CounterKey("acme", "prod", "billing", "search", "/sales", "2026-12-10").display());
        assertEquals("acme/products/billing//:2026-12",
                new CounterKey("acme", "products", "billing", null, "/", "2026-12").display());
    }
}
