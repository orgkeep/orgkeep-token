package org.orgkeep.token.quota;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The reference {@link CounterStore}: the counters in memory, behind one lock. For an API with a single instance, for
 * tests and for demos.
 * <p>
 * <strong>Several instances of an API need a shared store</strong> (Redis, a database): each instance would otherwise
 * count on its own, and the counters are lost at a restart.
 * <p>
 * One lock for every key: the check of all the hard counters and the increments are one atomic step. Simple and
 * correct at this scale; a lock per key would add a lock-ordering problem for nothing.
 * <p>
 * The counters of past periods are dropped (lazily, at most once a minute): an in-memory store is not a billing record.
 */
public class InMemoryCounterStore implements CounterStore {
    private static final Duration PURGE_EVERY = Duration.ofMinutes(1);

    /** The value of a counter, and when its period ends. */
    private static final class Slot {
        private long value;
        private final Instant periodEnd;

        private Slot(Instant periodEnd) {
            this.periodEnd = periodEnd;
        }
    }

    private final Clock clock;
    private final Map<CounterKey, Slot> slots = new HashMap<>();
    private Instant lastPurge;

    /** A store on the system clock. */
    public InMemoryCounterStore() {
        this(Clock.systemUTC());
    }

    /**
     * @param clock tells when the periods of the counters are over (a fixed or movable clock in tests)
     */
    public InMemoryCounterStore(Clock clock) {
        this.clock = clock;
        this.lastPurge = clock.instant();
    }

    @Override
    public synchronized StoreResult consume(List<Counter> counters) {
        purgeIfDue();
        List<Long> current = new ArrayList<>();
        boolean full = false;
        for (Counter counter : counters) {
            Slot slot = slots.get(counter.key());
            long value = slot == null ? 0 : slot.value;
            current.add(value);
            if (counter.limit() == Limit.HARD && value >= counter.quota()) {
                full = true;
            }
        }
        if (full) {
            return new StoreResult(false, current);
        }
        List<Long> values = new ArrayList<>();
        for (Counter counter : counters) {
            Slot slot = slots.computeIfAbsent(counter.key(), key -> new Slot(counter.periodEnd()));
            slot.value++;
            values.add(slot.value);
        }
        return new StoreResult(true, values);
    }

    private void purgeIfDue() {
        Instant now = clock.instant();
        if (Duration.between(lastPurge, now).compareTo(PURGE_EVERY) >= 0) {
            slots.values().removeIf(slot -> !slot.periodEnd.isAfter(now));
            lastPurge = now;
        }
    }

    /** The number of counters kept, for tests. */
    synchronized int size() {
        return slots.size();
    }
}
