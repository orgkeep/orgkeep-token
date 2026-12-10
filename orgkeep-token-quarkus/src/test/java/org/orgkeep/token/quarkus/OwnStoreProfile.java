package org.orgkeep.token.quarkus;

import io.quarkus.test.junit.QuarkusTestProfile;

import java.util.Set;

/** Enables the {@link SharedStore} of the application, which must replace the default store of the library. */
public class OwnStoreProfile implements QuarkusTestProfile {
    @Override
    public Set<Class<?>> getEnabledAlternatives() {
        return Set.of(SharedStore.class);
    }
}
