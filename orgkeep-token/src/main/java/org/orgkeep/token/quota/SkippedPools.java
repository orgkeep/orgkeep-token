package org.orgkeep.token.quota;

/**
 * What {@link QuotaCounter} does with a pool it cannot read (an unknown cycle, a quota that is not a number).
 */
public enum SkippedPools {
    /**
     * The default: the pool is neither checked nor counted, logged at WARN and listed in
     * {@link Consumption#skipped()}. The token contract asks readers to accept unknown values without failing: a
     * library that refused every call on an unknown future cycle would break the APIs at an Orgkeep upgrade.
     */
    IGNORE,
    /**
     * The call is refused with {@link Outcome#UNREADABLE_POOL} and nothing is counted. The safe choice when money is
     * involved: one setting away.
     */
    REFUSE
}
