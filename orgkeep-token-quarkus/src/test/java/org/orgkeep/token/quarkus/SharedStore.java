package org.orgkeep.token.quarkus;

import jakarta.enterprise.inject.Alternative;
import jakarta.inject.Singleton;
import org.orgkeep.token.quota.Counter;
import org.orgkeep.token.quota.CounterStore;
import org.orgkeep.token.quota.StoreResult;

import java.util.List;

/** A store of the application (a shared one, in real life), enabled only by {@link OwnStoreProfile}. */
@Alternative
@Singleton
public class SharedStore implements CounterStore {
    @Override
    public StoreResult consume(List<Counter> counters) {
        throw new UnsupportedOperationException("not used by the tests");
    }
}
