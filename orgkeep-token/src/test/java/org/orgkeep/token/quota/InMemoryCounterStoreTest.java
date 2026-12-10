package org.orgkeep.token.quota;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class InMemoryCounterStoreTest {
    private static final Instant NOON = Instant.parse("2026-12-10T12:00:00Z");
    private static final Instant MIDNIGHT = Instant.parse("2026-12-11T00:00:00Z");

    private final MovableClock clock = new MovableClock(NOON);
    private final InMemoryCounterStore store = new InMemoryCounterStore(clock);

    private static Counter counter(String pool, long quota, Limit limit, String period, Instant end) {
        return new Counter(new CounterKey("acme", "prod", "billing", "search", pool, period), quota, limit, end);
    }

    private static Counter hard(String pool, long quota) {
        return counter(pool, quota, Limit.HARD, "2026-12-10", MIDNIGHT);
    }

    @Test
    void incrementsEveryCounterAndReturnsTheValuesInOrder() {
        store.consume(List.of(hard("/", 10)));
        StoreResult result = store.consume(List.of(hard("/sales", 10), hard("/", 10)));

        assertThat(result.incremented()).isTrue();
        assertThat(result.values()).containsExactly(1L, 2L);
    }

    @Test
    void refusesAtomicallyWhenAHardCounterIsFull() {
        store.consume(List.of(hard("/sales", 1)));

        StoreResult refused = store.consume(List.of(hard("/", 10), hard("/sales", 1)));

        assertThat(refused.incremented()).isFalse();
        assertThat(refused.values()).containsExactly(0L, 1L);
        // "/" was not incremented by the refused call
        assertThat(store.consume(List.of(hard("/", 10))).values()).containsExactly(1L);
    }

    @Test
    void aSoftCounterIsIncrementedPastItsQuota() {
        Counter soft = counter("/", 1, Limit.SOFT, "2026-12-10", MIDNIGHT);
        store.consume(List.of(soft));

        StoreResult second = store.consume(List.of(soft));

        assertThat(second.incremented()).isTrue();
        assertThat(second.values()).containsExactly(2L);
    }

    @Test
    void anEmptyListIsIncrementedWithNoValue() {
        StoreResult result = store.consume(List.of());

        assertThat(result.incremented()).isTrue();
        assertThat(result.values()).isEmpty();
    }

    @Test
    void countersOfPastPeriodsAreDropped() {
        store.consume(List.of(hard("/", 10), hard("/sales", 10)));
        assertThat(store.size()).isEqualTo(2);

        // the period is over, and the minute of the last purge too
        clock.now = MIDNIGHT.plus(Duration.ofMinutes(2));
        store.consume(List.of(counter("/", 10, Limit.HARD, "2026-12-11", MIDNIGHT.plus(Duration.ofDays(1)))));

        assertThat(store.size()).isEqualTo(1);
    }
}
