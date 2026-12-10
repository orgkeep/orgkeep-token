package org.orgkeep.token.quota;

import org.junit.jupiter.api.Test;
import org.orgkeep.token.OrgkeepToken;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QuotaCounterTest {
    private static final Instant NOON = Instant.parse("2026-12-10T12:00:00Z");

    private static final Pool ORG = new Pool("/", 200, Limit.HARD, Cycle.DAILY);
    private static final Pool SALES = new Pool("/sales", 50, Limit.HARD, Cycle.DAILY);

    private final MovableClock clock = new MovableClock(NOON);
    private final QuotaCounter counters = new QuotaCounter(new InMemoryCounterStore(clock), clock);

    private static PoolReading reading(Pool... pools) {
        return new PoolReading(List.of(pools), List.of());
    }

    private Consumption consume(String organisation, Pool... pools) {
        return counters.consume(organisation, "prod", "billing", "search", reading(pools));
    }

    @Test
    void everyPoolIsIncremented() {
        consume("acme", ORG, SALES);
        Consumption second = consume("acme", ORG, SALES);

        assertTrue(second.allowed());
        assertEquals(Outcome.COUNTED, second.outcome());
        assertEquals("acme", second.organisation());
        assertTrue(second.fullPools().isEmpty());
        assertEquals(0, second.retryAfterSeconds());
        PoolUsage org = second.pools().get(0);
        assertEquals(2, org.used());
        assertEquals(198, org.remaining());
        assertEquals("hard", org.limit());
        assertEquals("daily", org.cycle());
        assertEquals("2026-12-10", org.period());
        assertEquals("acme/prod/billing/search//:2026-12-10", org.key());
        PoolUsage sales = second.pools().get(1);
        assertEquals(2, sales.used());
        assertEquals(48, sales.remaining());
        assertEquals("acme/prod/billing/search//sales:2026-12-10", sales.key());
    }

    @Test
    void fullTeamPoolRefusesAndCountsNothing() {
        for (int i = 0; i < 50; i++) {
            assertTrue(consume("acme", ORG, SALES).allowed());
        }

        Consumption refused = consume("acme", ORG, SALES);
        Consumption refusedAgain = consume("acme", ORG, SALES);

        assertFalse(refused.allowed());
        assertEquals(Outcome.QUOTA_EXCEEDED, refused.outcome());
        assertEquals(List.of("/sales"), refused.fullPools());
        // noon to the next UTC midnight
        assertEquals(12 * 3600, refused.retryAfterSeconds());
        // the organisation pool was not incremented by the refused calls
        assertEquals(50, refused.pools().get(0).used());
        assertEquals(50, refused.pools().get(1).used());
        assertEquals(50, refusedAgain.pools().get(0).used());
    }

    @Test
    void retryAfterIsTheLongestOfTheFullPools() {
        Pool daily = new Pool("/", 1, Limit.HARD, Cycle.DAILY);
        Pool monthly = new Pool("/sales", 1, Limit.HARD, Cycle.MONTHLY);
        consume("acme", daily, monthly);

        Consumption refused = consume("acme", daily, monthly);

        assertEquals(List.of("/", "/sales"), refused.fullPools());
        // noon on the 10th to the 1st of January
        assertEquals(21 * 24 * 3600 + 12 * 3600, refused.retryAfterSeconds());
    }

    @Test
    void retryAfterIsAtLeastOneSecond() {
        clock.now = Instant.parse("2026-12-10T23:59:59.9Z");
        Pool pool = new Pool("/", 1, Limit.HARD, Cycle.DAILY);
        consume("acme", pool);

        assertEquals(1, consume("acme", pool).retryAfterSeconds());
    }

    @Test
    void softPoolPastItsQuotaIsAllowedAndRecordsTheOverage() {
        Pool soft = new Pool("/", 2, Limit.SOFT, Cycle.DAILY);
        consume("acme", soft);
        consume("acme", soft);

        Consumption third = consume("acme", soft);

        assertTrue(third.allowed());
        assertEquals(3, third.pools().get(0).used());
        assertEquals(0, third.pools().get(0).remaining());
        assertEquals(1, third.pools().get(0).overage());
        assertEquals("soft", third.pools().get(0).limit());
    }

    @Test
    void fullHardTeamPoolRefusesEvenWithASoftOrganisationPool() {
        Pool softOrg = new Pool("/", 100, Limit.SOFT, Cycle.DAILY);
        Pool team = new Pool("/sales", 1, Limit.HARD, Cycle.DAILY);
        assertTrue(consume("acme", softOrg, team).allowed());

        Consumption refused = consume("acme", softOrg, team);

        assertFalse(refused.allowed());
        assertEquals(List.of("/sales"), refused.fullPools());
        assertEquals(1, refused.pools().get(0).used());
    }

    @Test
    void counterStartsAgainInTheNextPeriod() {
        Pool pool = new Pool("/", 3, Limit.HARD, Cycle.DAILY);
        for (int i = 0; i < 3; i++) {
            consume("acme", pool);
        }
        assertFalse(consume("acme", pool).allowed());

        clock.now = Instant.parse("2026-12-11T00:00:01Z");
        Consumption next = consume("acme", pool);

        assertTrue(next.allowed());
        assertEquals(1, next.pools().get(0).used());
        assertEquals("2026-12-11", next.pools().get(0).period());
    }

    @Test
    void countersAreIsolated() {
        PoolReading pool = reading(new Pool("/", 1, Limit.HARD, Cycle.DAILY));
        assertTrue(counters.consume("acme", "prod", "billing", "search", pool).allowed());

        assertTrue(counters.consume("globex", "prod", "billing", "search", pool).allowed());
        assertTrue(counters.consume("acme", "prod", "shop", "search", pool).allowed());
        assertTrue(counters.consume("acme", "prod", "billing", "dig", pool).allowed());
        assertTrue(counters.consume("acme", "sandbox", "billing", "search", pool).allowed());
        // a simple product (no feature) is its own counter
        assertTrue(counters.consume("acme", "prod", "billing", null, pool).allowed());

        assertFalse(counters.consume("acme", "prod", "billing", "search", pool).allowed());
    }

    @Test
    void notMeteredWhenThereIsNoPool() {
        Consumption none = counters.consume("acme", "prod", "billing", "search", reading());

        assertTrue(none.allowed());
        assertEquals(Outcome.NOT_METERED, none.outcome());
        assertTrue(none.pools().isEmpty());
    }

    @Test
    void noOrganisationNoCall() {
        assertEquals(Outcome.NO_ORGANISATION, consume(null, ORG).outcome());
        assertEquals(Outcome.NO_ORGANISATION, consume("", ORG).outcome());
        // even a call that has no pool
        Consumption none = counters.consume(null, "prod", "billing", "search", reading());
        assertEquals(Outcome.NO_ORGANISATION, none.outcome());
        assertFalse(none.allowed());
    }

    @Test
    void unreadablePoolsAreIgnoredByDefault() {
        PoolReading withSkipped = new PoolReading(List.of(ORG), List.of(new SkippedPool("/x", SkipReason.NO_QUOTA)));

        Consumption consumption = counters.consume("acme", "prod", "billing", "search", withSkipped);

        assertEquals(Outcome.COUNTED, consumption.outcome());
        assertEquals(List.of(new SkippedPool("/x", SkipReason.NO_QUOTA)), consumption.skipped());
        assertEquals(1, consumption.pools().get(0).used());
    }

    @Test
    void unreadablePoolsRefuseTheCallWhenAsked() {
        QuotaCounter strict = new QuotaCounter(new InMemoryCounterStore(clock), clock, SkippedPools.REFUSE);
        PoolReading withSkipped = new PoolReading(List.of(ORG), List.of(new SkippedPool("/x", SkipReason.UNKNOWN_CYCLE)));

        Consumption refused = strict.consume("acme", "prod", "billing", "search", withSkipped);

        assertEquals(Outcome.UNREADABLE_POOL, refused.outcome());
        assertFalse(refused.allowed());
        assertTrue(refused.pools().isEmpty());
        // nothing was counted
        assertEquals(1, strict.consume("acme", "prod", "billing", "search", reading(ORG)).pools().get(0).used());
    }

    @Test
    void consumesFromAToken() {
        OrgkeepToken token = OrgkeepToken.of(Map.of(
                "organization", List.of("acme"),
                "prod.billing.search", Map.of("quotas", List.of(Map.of("pool", "/", "quota", 1, "cycle", "daily"))),
                "prod.shop", Map.of("quotas", List.of(Map.of("pool", "/", "quota", 5, "cycle", "monthly")))));

        Consumption feature = counters.consume(token, "prod", "billing", "search");
        Consumption product = counters.consume(token, "prod", "shop");

        assertEquals(Outcome.COUNTED, feature.outcome());
        assertEquals("acme/prod/billing/search//:2026-12-10", feature.pools().get(0).key());
        assertEquals("acme/prod/shop//:2026-12", product.pools().get(0).key());
        assertEquals(Outcome.QUOTA_EXCEEDED, counters.consume(token, "prod", "billing", "search").outcome());
        assertEquals(Outcome.NO_ORGANISATION,
                counters.consume(OrgkeepToken.of(Map.of()), "prod", "billing", "search").outcome());
    }

    @Test
    void namesFromTheCodeMustBeSlugs() {
        assertThrows(IllegalArgumentException.class,
                () -> counters.consume("acme", "Prod", "billing", "search", reading(ORG)));
        assertThrows(IllegalArgumentException.class,
                () -> counters.consume("acme", "prod", "bill/ing", null, reading(ORG)));
        assertThrows(IllegalArgumentException.class,
                () -> counters.consume("acme", "prod", "billing", "se:arch", reading(ORG)));
    }

    @Test
    void concurrentCallsNeverExceedAHardQuota() throws Exception {
        PoolReading pool = reading(new Pool("/", 500, Limit.HARD, Cycle.DAILY));
        int threads = 16;
        AtomicInteger allowed = new AtomicInteger();
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        try {
            List<Future<?>> futures = new ArrayList<>();
            for (int t = 0; t < threads; t++) {
                futures.add(executor.submit(() -> {
                    start.await();
                    for (int i = 0; i < 100; i++) {
                        if (counters.consume("acme", "prod", "billing", "search", pool).allowed()) {
                            allowed.incrementAndGet();
                        }
                    }
                    return null;
                }));
            }
            start.countDown();
            for (Future<?> future : futures) {
                future.get(30, TimeUnit.SECONDS);
            }
        } finally {
            executor.shutdownNow();
        }

        assertEquals(500, allowed.get());
        Consumption after = counters.consume("acme", "prod", "billing", "search", pool);
        assertFalse(after.allowed());
        assertEquals(500, after.pools().get(0).used());
    }
}
