package org.orgkeep.token.quarkus;

import io.quarkus.arc.DefaultBean;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Singleton;
import org.orgkeep.token.quota.CounterStore;
import org.orgkeep.token.quota.InMemoryCounterStore;
import org.orgkeep.token.quota.QuotaCounter;

import java.time.Clock;

/** The quota beans. Each can be replaced by a bean of the application (the default ones step aside). */
public class QuotaBeans {

    /** In memory, per instance (see {@link StartupChecks}): declare a {@link CounterStore} bean to share it. */
    @Produces
    @Singleton
    @DefaultBean
    CounterStore counterStore() {
        return new InMemoryCounterStore(Clock.systemUTC());
    }

    @Produces
    @Singleton
    @DefaultBean
    QuotaCounter quotaCounter(CounterStore store, OrgkeepTokenConfig config) {
        return new QuotaCounter(store, Clock.systemUTC(), config.quota().skippedPools());
    }
}
