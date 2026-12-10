package org.orgkeep.token.quarkus;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;
import org.orgkeep.token.quota.CounterStore;

import static org.assertj.core.api.Assertions.assertThat;

/** A CounterStore bean of the application replaces the default one (and the QuotaCounter uses it). */
@QuarkusTest
@TestProfile(OwnStoreProfile.class)
class OwnCounterStoreQuarkusTest {
    @Inject
    CounterStore store;

    @Test
    void applicationStoreReplacesTheDefault() {
        assertThat(store.getClass().getSimpleName()).startsWith("SharedStore");
    }
}
