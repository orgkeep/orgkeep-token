package org.orgkeep.token;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CatalogAccessTest {
    private static final Map<String, Object> CLAIMS = Map.of(
            "resource_access", Map.of(
                    "prod", Map.of("roles", List.of("shop-repository", "billing:search", "billing:stats", "searcher")),
                    "sandbox", Map.of("roles", List.of("billing:dig")),
                    "org-acme", Map.of("roles", List.of("org-admin"))),
            "prod.billing", Map.of("params", Map.of("region", "eu", "retries", 3)),
            "prod.shop-repository", Map.of("quotas", List.of(Map.of("pool", "/", "quota", 1000, "cycle", "monthly"))),
            "prod.billing.search", Map.of("quotas", List.of(Map.of("pool", "/", "quota", 200, "cycle", "daily"))));

    private final CatalogAccess prod = OrgkeepToken.of(CLAIMS).catalog("prod");

    @Test
    void rolesOfTheCatalogOnly() {
        assertThat(prod.name()).isEqualTo("prod");
        assertThat(prod.roles()).containsExactly("billing:search", "billing:stats", "searcher", "shop-repository");
        assertThat(prod.hasRole("searcher")).isTrue();
        assertThat(prod.hasRole("billing:dig")).isFalse();
        assertThat(prod.hasRole("org-admin")).isFalse();
    }

    @Test
    void featuresAndProducts() {
        assertThat(prod.hasFeature("billing:search")).isTrue();
        assertThat(prod.hasFeature("billing", "search")).isTrue();
        assertThat(prod.hasFeature("billing:dig")).isFalse();
        assertThat(prod.hasProduct("shop-repository")).isTrue();
        assertThat(prod.hasProduct("billing")).isFalse();
    }

    @Test
    void anotherCatalogHasItsOwnRoles() {
        CatalogAccess sandbox = OrgkeepToken.of(CLAIMS).catalog("sandbox");

        assertThat(sandbox.hasFeature("billing:dig")).isTrue();
        assertThat(sandbox.hasFeature("billing:search")).isFalse();
    }

    @Test
    void noResourceAccessGivesNothing() {
        CatalogAccess none = OrgkeepToken.of(Map.of()).catalog("prod");

        assertThat(none.roles()).isEmpty();
        assertThat(none.hasFeature("billing:search")).isFalse();
        assertThat(none.pools("billing", "search").isEmpty()).isTrue();
        assertThat(none.params("billing")).isEmpty();
    }

    @Test
    void poolsOfAFeatureAndOfASimpleProduct() {
        assertThat(prod.pools("billing", "search").pools()).hasSize(1);
        assertThat(prod.pools("billing", "search").pools().get(0).quota()).isEqualTo(200);
        assertThat(prod.pools("shop-repository").pools().get(0).quota()).isEqualTo(1000);
        assertThat(prod.pools("billing", "dig").isEmpty()).isTrue();
        assertThat(prod.pools("billing").isEmpty()).isTrue();
    }

    @Test
    void params() {
        assertThat(prod.params("billing")).containsEntry("region", "eu").containsEntry("retries", 3);
        assertThat(prod.param("billing", "region")).contains("eu");
        assertThat(prod.param("billing", "missing")).isEmpty();
        assertThat(prod.params("shop-repository")).isEmpty();
    }

    @Test
    void paramsThatAreNotAnObjectGiveNothing() {
        CatalogAccess access = OrgkeepToken.of(Map.of("prod.billing", Map.of("params", "text"))).catalog("prod");

        assertThat(access.params("billing")).isEmpty();
    }

    @Test
    void invalidCodeArgumentsThrow() {
        assertThatThrownBy(() -> prod.hasFeature("Billing:search")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> prod.hasFeature("billing.search")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> prod.hasFeature("billing:")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> prod.hasFeature(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> prod.hasFeature("billing", null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> prod.hasProduct("Billing")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> prod.pools("bill.ing")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> prod.pools("billing", "se arch")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> prod.params("-billing")).isInstanceOf(IllegalArgumentException.class);
    }
}
