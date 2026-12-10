package org.orgkeep.token.quota;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.Locale;
import java.util.Optional;

/** The cycle of a pool: the counter starts again at each UTC period. */
public enum Cycle {
    /** One period per UTC day. */
    DAILY,
    /** One period per UTC month. */
    MONTHLY,
    /** One period per UTC year. */
    YEARLY;

    /** The cycle of the token ("daily", "monthly", "yearly"); empty for any other value (the pool is skipped). */
    public static Optional<Cycle> read(Object value) {
        if (value instanceof CharSequence text) {
            for (Cycle cycle : values()) {
                if (cycle.label().contentEquals(text)) {
                    return Optional.of(cycle);
                }
            }
        }
        return Optional.empty();
    }

    /** The value in the token and in the responses. */
    public String label() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The UTC period containing {@code now}: {@code 2026-12-10}, {@code 2026-12} or {@code 2026}. */
    public String period(Instant now) {
        ZonedDateTime utc = now.atZone(ZoneOffset.UTC);
        // Locale.ROOT: the digits are always 0-9, whatever the default locale
        return switch (this) {
            case DAILY -> String.format(Locale.ROOT, "%04d-%02d-%02d", utc.getYear(), utc.getMonthValue(),
                    utc.getDayOfMonth());
            case MONTHLY -> String.format(Locale.ROOT, "%04d-%02d", utc.getYear(), utc.getMonthValue());
            case YEARLY -> String.format(Locale.ROOT, "%04d", utc.getYear());
        };
    }

    /** The start of the UTC period containing {@code now}. */
    public Instant periodStart(Instant now) {
        ZonedDateTime utc = now.atZone(ZoneOffset.UTC);
        return switch (this) {
            case DAILY -> utc.toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant();
            case MONTHLY -> utc.toLocalDate().withDayOfMonth(1).atStartOfDay(ZoneOffset.UTC).toInstant();
            case YEARLY -> utc.toLocalDate().withDayOfYear(1).atStartOfDay(ZoneOffset.UTC).toInstant();
        };
    }

    /** The start of the next UTC period: when the counter starts again (for Retry-After). */
    public Instant nextPeriod(Instant now) {
        ZonedDateTime utc = now.atZone(ZoneOffset.UTC);
        return switch (this) {
            case DAILY -> utc.toLocalDate().plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();
            case MONTHLY -> utc.toLocalDate().withDayOfMonth(1).plusMonths(1).atStartOfDay(ZoneOffset.UTC).toInstant();
            case YEARLY -> utc.toLocalDate().withDayOfYear(1).plusYears(1).atStartOfDay(ZoneOffset.UTC).toInstant();
        };
    }
}
