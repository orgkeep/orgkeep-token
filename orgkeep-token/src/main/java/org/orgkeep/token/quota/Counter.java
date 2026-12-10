package org.orgkeep.token.quota;

import java.time.Instant;

/**
 * What a {@link CounterStore} checks and increments.
 *
 * @param key       the counter
 * @param quota     the quota of its pool
 * @param limit     hard or soft
 * @param periodEnd the end of the period of the counter: a store can set an expiry from it (plus its own retention if
 *                  the counters are kept for billing)
 */
public record Counter(CounterKey key, long quota, Limit limit, Instant periodEnd) {
}
