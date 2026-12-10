package org.orgkeep.token.quota;

/**
 * A pool that could not be read, and why.
 *
 * @param pool   the name of the pool; null when it is unknown
 * @param reason why it was skipped
 */
public record SkippedPool(String pool, SkipReason reason) {
}
