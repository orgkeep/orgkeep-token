package org.orgkeep.token;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.orgkeep.token.quota.Cycle;
import org.orgkeep.token.quota.Limit;
import org.orgkeep.token.quota.Pool;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Reads the tokens of the demo, in the format of Orgkeep 0.4 (see src/test/resources/tokens/README.md). */
class FixturesTest {
    private static final ObjectMapper JSON = new ObjectMapper();

    private static OrgkeepToken load(String name) throws IOException {
        try (InputStream in = FixturesTest.class.getResourceAsStream("/tokens/0.4/" + name)) {
            return OrgkeepToken.of(JSON.readValue(in, new TypeReference<Map<String, Object>>() { }));
        }
    }

    @Test
    void paulFullToken() throws IOException {
        OrgkeepToken token = load("paul-full.json");
        CatalogAccess prod = token.catalog("prod");

        assertThat(token.organisation()).contains("acme");
        assertThat(token.accountId()).contains("ACC-1");
        assertThat(token.orgAttribute("customer_id")).contains("C-42");
        assertThat(token.isLightweight()).isFalse();
        assertThat(prod.hasFeature("billing:search")).isTrue();
        assertThat(prod.hasFeature("billing:dig")).isFalse();
        assertThat(token.catalog("sandbox").roles()).isEmpty();
        // "/" first, whatever the order in the token
        assertThat(prod.pools("billing", "search").pools()).containsExactly(
                new Pool("/", 200, Limit.HARD, Cycle.DAILY), new Pool("/sales", 50, Limit.HARD, Cycle.DAILY));
        assertThat(prod.pools("shop", "search").pools())
                .containsExactly(new Pool("/", 100, Limit.SOFT, Cycle.DAILY));
        assertThat(prod.pools("billing", "stats").isEmpty()).isTrue();
    }

    @Test
    void paulIntrospectionAnswerHasTheSameRights() throws IOException {
        OrgkeepToken full = load("paul-full.json");
        OrgkeepToken introspected = load("paul-introspection.json");

        assertThat(introspected.isLightweight()).isFalse();
        assertThat(introspected.organisation()).isEqualTo(full.organisation());
        assertThat(introspected.catalog("prod").roles()).isEqualTo(full.catalog("prod").roles());
        assertThat(introspected.catalog("prod").pools("billing", "search"))
                .isEqualTo(full.catalog("prod").pools("billing", "search"));
    }

    @Test
    void paulLightweightTokenIsMarkedAndHasNoRights() throws IOException {
        OrgkeepToken token = load("paul-lightweight.json");

        assertThat(token.isLightweight()).isTrue();
        assertThat(token.organisation()).contains("acme");
        assertThat(token.subject()).isPresent();
        assertThat(token.accountId()).contains("ACC-1");
        assertThat(token.catalog("prod").roles()).isEmpty();
    }

    @Test
    void emmaFullToken() throws IOException {
        CatalogAccess prod = load("emma-full.json").catalog("prod");

        assertThat(prod.hasFeature("billing", "dig")).isTrue();
        assertThat(prod.pools("billing", "dig").pools()).containsExactly(new Pool("/", 100, Limit.HARD, Cycle.DAILY));
        assertThat(prod.hasFeature("shop:search")).isFalse();
    }

    @Test
    void serviceAccountToken() throws IOException {
        OrgkeepToken token = load("service-account.json");

        assertThat(token.organisation()).contains("acme");
        assertThat(token.accountId()).isEmpty();
        assertThat(token.catalog("prod").hasFeature("billing:search")).isTrue();
        // the service account was put in the team sales: the pool of the team and the one of the organisation
        assertThat(token.catalog("prod").pools("billing", "search").pools()).containsExactly(
                new Pool("/", 200, Limit.HARD, Cycle.DAILY), new Pool("/sales", 50, Limit.HARD, Cycle.DAILY));
        // as captured, "aud" is a plain string for a client credentials token, a list for a user token
        assertThat(token.claims().get("aud")).isEqualTo("prod");
        assertThat(token.orgAttribute("customer_id")).contains("C-42");
    }
}
