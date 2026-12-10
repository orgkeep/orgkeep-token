package org.orgkeep.token;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OrgkeepTokenTest {

    private static OrgkeepToken with(String claim, Object value) {
        Map<String, Object> claims = new HashMap<>();
        claims.put(claim, value);
        return OrgkeepToken.of(claims);
    }

    @Test
    void organisationIsTheFirstAlias() {
        assertThat(with("organization", List.of("acme")).organisation()).contains("acme");
        assertThat(with("organization", List.of("acme", "globex")).organisation()).contains("acme");
    }

    @Test
    void organisationIsEmptyWhenTheClaimIsUnusable() {
        assertThat(with("organization", List.of()).organisation()).isEmpty();
        assertThat(with("organization", List.of(42)).organisation()).isEmpty();
        assertThat(with("organization", "acme").organisation()).isEmpty();
        assertThat(OrgkeepToken.of(Map.of()).organisation()).isEmpty();
    }

    @Test
    void readsSubjectAndAccountId() {
        OrgkeepToken token = OrgkeepToken.of(Map.of("sub", "abc", "account_id", "ACC-1"));

        assertThat(token.subject()).contains("abc");
        assertThat(token.accountId()).contains("ACC-1");
        assertThat(with("sub", 12).subject()).isEmpty();
        assertThat(OrgkeepToken.of(Map.of()).accountId()).isEmpty();
    }

    @Test
    void orgAttributesKeepStringValuesOnly() {
        OrgkeepToken token = with("org", Map.of("customer_id", "C-42", "seats", 5, "nested", Map.of("a", "b")));

        assertThat(token.orgAttributes()).containsExactly(Map.entry("customer_id", "C-42"));
        assertThat(token.orgAttribute("customer_id")).contains("C-42");
        assertThat(token.orgAttribute("seats")).isEmpty();
        assertThat(with("org", "text").orgAttributes()).isEmpty();
    }

    @Test
    void lightweightMarkerIsTheBooleanTrueOnly() {
        assertThat(with("lightweight", true).isLightweight()).isTrue();
        assertThat(with("lightweight", "true").isLightweight()).isFalse();
        assertThat(with("lightweight", 1).isLightweight()).isFalse();
        assertThat(with("lightweight", false).isLightweight()).isFalse();
        assertThat(OrgkeepToken.of(Map.of()).isLightweight()).isFalse();
    }

    @Test
    void claimsAreUnmodifiableAndCopied() {
        Map<String, Object> source = new HashMap<>();
        List<String> aliases = new java.util.ArrayList<>(List.of("acme"));
        source.put("organization", aliases);
        OrgkeepToken token = OrgkeepToken.of(source);

        source.put("sub", "x");
        aliases.set(0, "globex");

        assertThat(token.organisation()).contains("acme");
        assertThat(token.subject()).isEmpty();
        assertThatThrownBy(() -> token.claims().put("a", "b")).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void unknownValueTypesAreTreatedLikeAMissingValue() {
        OrgkeepToken token = with("sub", new Object());

        assertThat(token.subject()).isEmpty();
        assertThat(token.claims().get("sub")).isNull();
    }

    @Test
    void ofNullIsEmpty() {
        OrgkeepToken token = OrgkeepToken.of(null);

        assertThat(token.claims()).isEmpty();
        assertThat(token.organisation()).isEmpty();
        assertThat(token.catalog("prod").roles()).isEmpty();
    }

    @Test
    void catalogNameMustBeASlug() {
        OrgkeepToken token = OrgkeepToken.of(Map.of());

        assertThatThrownBy(() -> token.catalog("Prod")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> token.catalog(null)).isInstanceOf(IllegalArgumentException.class);
    }
}
