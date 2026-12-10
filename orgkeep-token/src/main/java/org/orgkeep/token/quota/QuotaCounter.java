package org.orgkeep.token.quota;

import org.orgkeep.token.OrgkeepToken;
import org.orgkeep.token.Slugs;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Counts a call against the pools of a token, with the "all" strategy of the documentation: a call counts against
 * every pool of the claim, the pool of the organisation and the pool of the team of the member. Every hard pool must
 * have room, otherwise nothing is counted; a soft pool past its quota lets the call through and records the overage.
 * <p>
 * The call is counted before the work: a failure afterwards is not refunded.
 * <p>
 * The counters are in a {@link CounterStore}, which does the atomic check-and-increment. Thread-safe if the store is.
 * The counter key is {@code (organisation, catalog, product, [feature], pool, period)}: the organisation comes from
 * the verified token, the catalog, product and feature from the code of the API (never from the request), the pool
 * from the token and the period (UTC) from the cycle of the pool.
 */
public class QuotaCounter {
    private static final System.Logger LOG = System.getLogger("org.orgkeep.token.quota");

    private final CounterStore store;
    private final Clock clock;
    private final SkippedPools skippedPools;

    /** Unreadable pools are ignored ({@link SkippedPools#IGNORE}). */
    public QuotaCounter(CounterStore store, Clock clock) {
        this(store, clock, SkippedPools.IGNORE);
    }

    /**
     * @param store        where the counters live
     * @param clock        gives the current time, hence the period (UTC)
     * @param skippedPools what to do with a pool that cannot be read
     */
    public QuotaCounter(CounterStore store, Clock clock, SkippedPools skippedPools) {
        this.store = store;
        this.clock = clock;
        this.skippedPools = skippedPools;
    }

    /**
     * Counts a call of a simple product (a claim {@code <catalog>.<product>}).
     *
     * @throws IllegalArgumentException if the catalog or the product is not a slug
     */
    public Consumption consume(OrgkeepToken token, String catalog, String product) {
        return consume(token.organisation().orElse(null), catalog, product, null,
                token.catalog(catalog).pools(product));
    }

    /**
     * Counts a call of a metered feature (a claim {@code <catalog>.<product>.<feature>}).
     *
     * @throws IllegalArgumentException if a name is not a slug
     */
    public Consumption consume(OrgkeepToken token, String catalog, String product, String feature) {
        return consume(token.organisation().orElse(null), catalog, product, feature,
                token.catalog(catalog).pools(product, feature));
    }

    /**
     * The general form, for a caller that has read the pools itself.
     * <ol>
     * <li>no organisation (null or empty): {@code NO_ORGANISATION}, nothing counted;</li>
     * <li>skipped pools are logged at WARN; with {@link SkippedPools#REFUSE} and a skipped pool:
     * {@code UNREADABLE_POOL}, nothing counted;</li>
     * <li>no readable pool: {@code NOT_METERED};</li>
     * <li>otherwise the store checks the hard pools and increments all: {@code COUNTED}, or {@code QUOTA_EXCEEDED}
     * with the full pools and a retry delay.</li>
     * </ol>
     *
     * @param organisation the alias of the organisation, from the verified claims
     * @param catalog      the catalog (a slug)
     * @param product      the product (a slug)
     * @param feature      the feature (a slug); null for a simple product
     * @param reading      the pools
     * @throws IllegalArgumentException if a name is not a slug
     */
    public Consumption consume(String organisation, String catalog, String product, String feature,
                               PoolReading reading) {
        Slugs.require("catalog", catalog);
        Slugs.require("product", product);
        if (feature != null) {
            Slugs.require("feature", feature);
        }
        if (organisation == null || organisation.isEmpty()) {
            return new Consumption(Outcome.NO_ORGANISATION, null, List.of(), List.of(), reading.skipped(),
                    Duration.ZERO);
        }
        for (SkippedPool skipped : reading.skipped()) {
            LOG.log(System.Logger.Level.WARNING, "Pool skipped for {0}/{1}/{2}{3}: {4} ({5})", organisation, catalog,
                    product, feature == null ? "" : "/" + feature, skipped.pool(), skipped.reason());
        }
        if (skippedPools == SkippedPools.REFUSE && !reading.skipped().isEmpty()) {
            return new Consumption(Outcome.UNREADABLE_POOL, organisation, List.of(), List.of(), reading.skipped(),
                    Duration.ZERO);
        }
        if (reading.isEmpty()) {
            return new Consumption(Outcome.NOT_METERED, organisation, List.of(), List.of(), reading.skipped(),
                    Duration.ZERO);
        }

        Instant now = clock.instant();
        List<Pool> pools = reading.pools();
        List<Counter> counters = new ArrayList<>();
        for (Pool pool : pools) {
            CounterKey key = new CounterKey(organisation, catalog, product, feature, pool.name(),
                    pool.cycle().period(now));
            counters.add(new Counter(key, pool.quota(), pool.limit(), pool.cycle().nextPeriod(now)));
        }
        StoreResult result = store.consume(counters);

        List<PoolUsage> usages = new ArrayList<>();
        List<String> fullPools = new ArrayList<>();
        long retryAfter = 0;
        for (int i = 0; i < pools.size(); i++) {
            Pool pool = pools.get(i);
            Counter counter = counters.get(i);
            long used = result.values().get(i);
            if (!result.incremented() && pool.limit() == Limit.HARD && used >= pool.quota()) {
                fullPools.add(pool.name());
                long millis = Duration.between(now, counter.periodEnd()).toMillis();
                long seconds = Math.max(1, (millis + 999) / 1000);
                retryAfter = Math.max(retryAfter, seconds);
            }
            long overage = pool.limit() == Limit.SOFT ? Math.max(0, used - pool.quota()) : 0;
            usages.add(new PoolUsage(pool.name(), pool.quota(), pool.limit().label(), pool.cycle().label(),
                    counter.key().period(), counter.key().display(), used, Math.max(0, pool.quota() - used), overage));
        }
        Outcome outcome = result.incremented() ? Outcome.COUNTED : Outcome.QUOTA_EXCEEDED;
        return new Consumption(outcome, organisation, usages, fullPools, reading.skipped(),
                Duration.ofSeconds(retryAfter));
    }
}
