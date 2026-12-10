package org.orgkeep.token;

import java.util.regex.Pattern;

/**
 * Validation of the names that the code of an API gives to the library (catalog, product, feature).
 * <p>
 * These names are slugs in Orgkeep ({@code [a-z0-9]([a-z0-9-]*[a-z0-9])?}, never a dot or a colon), which is what makes
 * the claim names {@code <catalog>.<product>[.<feature>]} unambiguous. A name that is not a slug is a programming
 * error (it comes from the code of the API, never from the request or the token), so it throws instead of reading
 * nothing.
 * <p>
 * Public only because the {@code quota} package needs it; not meant to be used by applications.
 */
public final class Slugs {
    private static final Pattern SLUG = Pattern.compile("[a-z0-9]([a-z0-9-]*[a-z0-9])?");

    private Slugs() {
    }

    /**
     * Checks that a value is a slug.
     *
     * @param what  what the value is ("catalog", "product", "feature"), for the message
     * @param value the value
     * @return the value
     * @throws IllegalArgumentException if the value is null or not a slug
     */
    public static String require(String what, String value) {
        if (value == null || !SLUG.matcher(value).matches()) {
            throw new IllegalArgumentException("The " + what + " must be a slug ([a-z0-9]([a-z0-9-]*[a-z0-9])?): " + value);
        }
        return value;
    }
}
