package org.orgkeep.token.quota;

/** What happened to a call that was counted. */
public enum Outcome {
    /** Every readable pool had room (or is soft): the call was counted. Allowed. */
    COUNTED,
    /** No pool to count (a permission, or a product without quota): nothing was counted. Allowed. */
    NOT_METERED,
    /** A hard pool is full: nothing was counted. Refused. */
    QUOTA_EXCEEDED,
    /** The token has no organisation: nothing was counted. Refused. */
    NO_ORGANISATION,
    /** A pool could not be read and the policy is {@link SkippedPools#REFUSE}: nothing was counted. Refused. */
    UNREADABLE_POOL
}
