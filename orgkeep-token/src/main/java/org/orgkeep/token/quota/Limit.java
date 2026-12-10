package org.orgkeep.token.quota;

import java.util.Locale;

/**
 * What happens when a pool is full: a hard pool refuses the call, a soft pool lets it through and records the overage.
 */
public enum Limit {
    /** A full pool refuses the call. */
    HARD,
    /** A full pool lets the call through; the overage is recorded. */
    SOFT;

    /**
     * Lenient reading, as the token format requires: only the string "soft" is soft; an absent value, "hard", any other
     * string or a number is hard.
     */
    public static Limit read(Object value) {
        return value instanceof CharSequence text && "soft".contentEquals(text) ? SOFT : HARD;
    }

    /** The value in the token and in the responses: "hard" or "soft". */
    public String label() {
        return name().toLowerCase(Locale.ROOT);
    }
}
