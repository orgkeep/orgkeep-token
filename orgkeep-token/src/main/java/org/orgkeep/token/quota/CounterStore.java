package org.orgkeep.token.quota;

import java.util.List;

/**
 * Where the counters live. The one thing that varies between APIs, hence the interface: {@link QuotaCounter} decides
 * what to count, the store does the atomic step.
 * <p>
 * Contract of {@link #consume(List)}:
 * <ul>
 * <li>atomic for the whole list: no other call sees (or changes) the counters between the check and the increments;</li>
 * <li>if any {@link Limit#HARD} counter has a current value {@code >= quota}, change nothing and return the current
 * values with {@code incremented=false};</li>
 * <li>otherwise add 1 to every counter (a soft counter too, even past its quota) and return the new values with
 * {@code incremented=true};</li>
 * <li>the values are in the order of the list; an empty list returns {@code incremented=true} and no value;</li>
 * <li>thread-safe.</li>
 * </ul>
 * The atomic step belongs to the store because only the store can make it atomic across instances of the API: an API
 * deployed on several instances needs a shared store (a Redis Lua script or {@code MULTI}, a SQL transaction), not
 * {@link InMemoryCounterStore}. A store may drop a counter after its {@link Counter#periodEnd()}, or keep it for
 * reports and billing.
 * <p>
 * An API that serves several realms (several issuers) prefixes the keys with the issuer itself: the realm is not part
 * of {@link CounterKey}.
 */
public interface CounterStore {

    /**
     * Checks the hard counters and, if all have room, increments every counter, in one atomic step.
     *
     * @param counters the counters of one call
     */
    StoreResult consume(List<Counter> counters);
}
