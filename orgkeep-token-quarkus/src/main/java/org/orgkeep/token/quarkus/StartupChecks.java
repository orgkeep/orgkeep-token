package org.orgkeep.token.quarkus;

import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.enterprise.inject.Instance;
import org.eclipse.microprofile.config.Config;
import org.eclipse.microprofile.config.ConfigProvider;
import org.jboss.logging.Logger;
import org.orgkeep.token.quota.CounterStore;
import org.orgkeep.token.quota.InMemoryCounterStore;

import java.util.stream.StreamSupport;

/** The warnings at startup: settings that leave the application working, but not as one would expect. */
@ApplicationScoped
public class StartupChecks {
    private static final Logger log = Logger.getLogger(StartupChecks.class);

    void onStart(@Observes StartupEvent event, OrgkeepTokenConfig config, Instance<CounterStore> store) {
        Config all = ConfigProvider.getConfig();
        String prefix = "quarkus.oidc." + config.lightweightTenant() + ".";
        boolean tenantExists = StreamSupport.stream(all.getPropertyNames().spliterator(), false)
                .anyMatch(name -> name.startsWith(prefix));
        if (tenantExists && !hasSecret(all, prefix)) {
            // the tenant stays: a marked token is never sent to the default tenant, it gets a 401
            log.warnf("No secret for the catalog %s (%scredentials.secret): the lightweight tokens will be refused",
                    config.catalog(), prefix);
        }
        if (store.get() instanceof InMemoryCounterStore) {
            log.warn("The quota counters are in memory, per instance: with several instances of the API, each one "
                    + "counts on its own. Declare a CounterStore bean (shared store) to count across instances.");
        }
    }

    private static boolean hasSecret(Config all, String prefix) {
        return notBlank(all, prefix + "credentials.secret") || notBlank(all, prefix + "credentials.client-secret.value");
    }

    private static boolean notBlank(Config all, String name) {
        return all.getOptionalValue(name, String.class).filter(value -> !value.isBlank()).isPresent();
    }
}
