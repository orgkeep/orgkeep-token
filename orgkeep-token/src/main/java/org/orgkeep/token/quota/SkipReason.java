package org.orgkeep.token.quota;

/** Why a pool of a claim could not be read. */
public enum SkipReason {
    /** The entry of the list is not an object. */
    NOT_AN_OBJECT,
    /** The entry has no non-empty string {@code pool}. */
    NO_POOL_NAME,
    /** The {@code quota} is missing or is not a positive integral number (for example a pool written before 0.4). */
    NO_QUOTA,
    /** The {@code cycle} is not daily, monthly or yearly. */
    UNKNOWN_CYCLE
}
