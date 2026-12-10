package org.orgkeep.token.quota;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PoolReadingTest {

    private static Map<String, Object> claim(Object... entries) {
        return Map.of("quotas", List.of(entries));
    }

    private static Map<String, Object> entry(Object pool, Object quota, Object cycle) {
        return Map.of("pool", pool, "quota", quota, "cycle", cycle);
    }

    @Test
    void readsOnePool() {
        PoolReading reading = PoolReading.read(claim(entry("/", 200, "daily")));

        assertEquals(List.of(new Pool("/", 200, Limit.HARD, Cycle.DAILY)), reading.pools());
        assertTrue(reading.skipped().isEmpty());
        assertFalse(reading.isEmpty());
        assertTrue(reading.pools().get(0).isOrganisationPool());
    }

    @Test
    void organisationPoolFirstThenTeamsByName() {
        PoolReading reading = PoolReading.read(claim(
                entry("/sales", 50, "daily"), entry("/accounting", 10, "daily"), entry("/", 200, "daily")));

        assertEquals(List.of("/", "/accounting", "/sales"), reading.pools().stream().map(Pool::name).toList());
    }

    @Test
    void limitIsSoftOnlyForTheStringSoft() {
        assertEquals(Limit.SOFT, Limit.read("soft"));
        assertEquals(Limit.HARD, Limit.read(null));
        assertEquals(Limit.HARD, Limit.read("hard"));
        assertEquals(Limit.HARD, Limit.read("weird"));
        assertEquals(Limit.HARD, Limit.read(200));
    }

    @Test
    void limitIsReadFromTheEntry() {
        PoolReading reading = PoolReading.read(claim(
                Map.of("pool", "/", "quota", 100, "limit", "soft", "cycle", "daily"),
                Map.of("pool", "/a", "quota", 100, "limit", 200, "cycle", "daily")));

        assertEquals(Limit.SOFT, reading.pools().get(0).limit());
        assertEquals(Limit.HARD, reading.pools().get(1).limit());
    }

    @Test
    void poolWithoutAReadableQuotaIsSkipped() {
        PoolReading reading = PoolReading.read(claim(
                Map.of("pool", "/missing", "cycle", "daily"),
                entry("/zero", 0, "daily"),
                entry("/negative", -5, "daily"),
                entry("/fraction", 1.5, "daily"),
                entry("/text", "200", "daily"),
                entry("/ok", 5, "daily")));

        assertEquals(List.of("/ok"), reading.pools().stream().map(Pool::name).toList());
        assertEquals(5, reading.skipped().size());
        assertTrue(reading.skipped().stream().allMatch(skipped -> skipped.reason() == SkipReason.NO_QUOTA));
    }

    @Test
    void integralQuotaWrittenAsADecimalIsAccepted() {
        assertEquals(200, PoolReading.read(claim(entry("/", 200.0, "daily"))).pools().get(0).quota());
    }

    @Test
    void poolWrittenBeforeZeroFourIsSkipped() {
        // limit was the number, there was no quota
        PoolReading reading = PoolReading.read(claim(Map.of("pool", "/", "limit", 200, "cycle", "daily")));

        assertTrue(reading.pools().isEmpty());
        assertEquals(List.of(new SkippedPool("/", SkipReason.NO_QUOTA)), reading.skipped());
    }

    @Test
    void poolWithAnUnknownCycleIsSkipped() {
        PoolReading reading = PoolReading.read(claim(entry("/", 200, "hourly")));

        assertTrue(reading.pools().isEmpty());
        assertEquals(List.of(new SkippedPool("/", SkipReason.UNKNOWN_CYCLE)), reading.skipped());
    }

    @Test
    void entryThatIsNotAnObjectIsSkipped() {
        PoolReading reading = PoolReading.read(claim("nope"));

        assertTrue(reading.pools().isEmpty());
        assertEquals(List.of(new SkippedPool(null, SkipReason.NOT_AN_OBJECT)), reading.skipped());
    }

    @Test
    void entryWithoutAPoolNameIsSkipped() {
        PoolReading reading = PoolReading.read(claim(
                Map.of("quota", 5, "cycle", "daily"), entry("", 5, "daily"), entry(7, 5, "daily")));

        assertTrue(reading.pools().isEmpty());
        assertEquals(3, reading.skipped().size());
        assertTrue(reading.skipped().stream().allMatch(skipped -> skipped.reason() == SkipReason.NO_POOL_NAME));
    }

    @Test
    void unknownKeysAreIgnoredAndADuplicateCountsOnce() {
        PoolReading reading = PoolReading.read(claim(
                Map.of("pool", "/", "quota", 200, "cycle", "daily", "future", "x"),
                entry("/", 999, "monthly")));

        assertEquals(List.of(new Pool("/", 200, Limit.HARD, Cycle.DAILY)), reading.pools());
        assertTrue(reading.skipped().isEmpty());
    }

    @Test
    void missingOrWrongClaimGivesNoPools() {
        assertTrue(PoolReading.read(null).isEmpty());
        assertTrue(PoolReading.read("text").isEmpty());
        assertTrue(PoolReading.read(Map.of()).isEmpty());
        assertTrue(PoolReading.read(Map.of("quotas", "text")).isEmpty());
    }
}
