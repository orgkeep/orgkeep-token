package org.orgkeep.token.quota;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Locale;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CycleTest {
    private static final Instant MIDDLE = Instant.parse("2026-12-10T23:59:59Z");
    private static final Instant END_OF_YEAR = Instant.parse("2026-12-31T23:59:59Z");
    private static final Instant LEAP_DAY = Instant.parse("2028-02-29T12:00:00Z");

    @Test
    void readsTheLabelsWhateverTheDefaultLocale() {
        Locale previous = Locale.getDefault();
        try {
            // in Turkish, "DAILY".toLowerCase() gives a dotless i; in Arabic, String.format writes other digits
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            assertEquals("daily", Cycle.DAILY.label());
            assertEquals(Optional.of(Cycle.DAILY), Cycle.read("daily"));
            assertEquals("hard", Limit.HARD.label());
            Locale.setDefault(Locale.forLanguageTag("ar-EG"));
            assertEquals("2026-12-10", Cycle.DAILY.period(MIDDLE));
        } finally {
            Locale.setDefault(previous);
        }
    }

    @Test
    void period() {
        assertEquals("2026-12-10", Cycle.DAILY.period(MIDDLE));
        assertEquals("2026-12", Cycle.MONTHLY.period(MIDDLE));
        assertEquals("2026", Cycle.YEARLY.period(MIDDLE));
        assertEquals("2026-12-31", Cycle.DAILY.period(END_OF_YEAR));
        assertEquals("2026-12", Cycle.MONTHLY.period(END_OF_YEAR));
        assertEquals("2026", Cycle.YEARLY.period(END_OF_YEAR));
        assertEquals("2028-02-29", Cycle.DAILY.period(LEAP_DAY));
    }

    @Test
    void periodStart() {
        assertEquals(Instant.parse("2026-12-10T00:00:00Z"), Cycle.DAILY.periodStart(MIDDLE));
        assertEquals(Instant.parse("2026-12-01T00:00:00Z"), Cycle.MONTHLY.periodStart(MIDDLE));
        assertEquals(Instant.parse("2026-01-01T00:00:00Z"), Cycle.YEARLY.periodStart(MIDDLE));
    }

    @Test
    void nextPeriod() {
        assertEquals(Instant.parse("2026-12-11T00:00:00Z"), Cycle.DAILY.nextPeriod(MIDDLE));
        assertEquals(Instant.parse("2027-01-01T00:00:00Z"), Cycle.MONTHLY.nextPeriod(MIDDLE));
        assertEquals(Instant.parse("2027-01-01T00:00:00Z"), Cycle.YEARLY.nextPeriod(MIDDLE));
        assertEquals(Instant.parse("2027-01-01T00:00:00Z"), Cycle.DAILY.nextPeriod(END_OF_YEAR));
        assertEquals(Instant.parse("2028-03-01T00:00:00Z"), Cycle.DAILY.nextPeriod(LEAP_DAY));
        assertEquals(Instant.parse("2028-03-01T00:00:00Z"), Cycle.MONTHLY.nextPeriod(LEAP_DAY));
    }

    @Test
    void readsOnlyTheThreeCycles() {
        assertEquals(Optional.of(Cycle.MONTHLY), Cycle.read("monthly"));
        assertEquals(Optional.empty(), Cycle.read("hourly"));
        assertEquals(Optional.empty(), Cycle.read(null));
        assertEquals(Optional.empty(), Cycle.read(3));
    }
}
