package org.orgkeep.token.quota;

import java.util.List;

/**
 * The answer of {@link CounterStore#consume(List)}.
 *
 * @param incremented true when every counter was incremented; false when a hard counter was full and nothing changed
 * @param values      the value of each counter, in the order of the request: after the increment, or unchanged
 */
public record StoreResult(boolean incremented, List<Long> values) {

    /** Copies the list. */
    public StoreResult {
        values = List.copyOf(values);
    }
}
