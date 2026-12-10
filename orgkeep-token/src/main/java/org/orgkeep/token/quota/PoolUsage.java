package org.orgkeep.token.quota;

/**
 * The state of a pool after a call.
 *
 * @param pool      the pool
 * @param quota     its quota
 * @param limit     "hard" or "soft"
 * @param cycle     "daily", "monthly" or "yearly"
 * @param period    the UTC period of the counter
 * @param key       the counter, in its documented form
 * @param used      the counter; on a refusal, the unchanged counter
 * @param remaining {@code max(0, quota - used)}
 * @param overage   for a soft pool, {@code max(0, used - quota)}; 0 for a hard pool
 */
public record PoolUsage(String pool, long quota, String limit, String cycle, String period, String key, long used,
                        long remaining, long overage) {
}
