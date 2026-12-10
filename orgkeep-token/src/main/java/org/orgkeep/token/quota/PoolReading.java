package org.orgkeep.token.quota;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The pools of a quota claim: the readable ones, and the ones that were skipped.
 *
 * @param pools   the readable pools, "/" first then the teams by name
 * @param skipped the pools that could not be read
 */
public record PoolReading(List<Pool> pools, List<SkippedPool> skipped) {

    /** Copies the lists, so a reading cannot change. */
    public PoolReading {
        pools = List.copyOf(pools);
        skipped = List.copyOf(skipped);
    }

    /** Tells whether there is nothing to count: no readable pool. */
    public boolean isEmpty() {
        return pools.isEmpty();
    }

    /**
     * Reads the claim of a feature or of a simple product: an object with a list {@code quotas} of objects
     * {@code {"pool": "/", "quota": 200, "limit": "soft", "cycle": "daily"}}. Input values are plain Java: Map,
     * Collection, CharSequence, Number.
     * <p>
     * Lenient, as the token format requires (a reader never fails on an unknown value):
     * <ul>
     * <li>{@code limit}: only "soft" is soft; absent, "hard", any other string or a number is hard;</li>
     * <li>{@code quota}: a positive integral number (200 or 200.0), otherwise the pool is skipped;</li>
     * <li>{@code cycle}: daily, monthly or yearly, otherwise the pool is skipped;</li>
     * <li>an entry that is not an object or has no non-empty string {@code pool} is skipped;</li>
     * <li>unknown keys are ignored, the same pool name twice counts once (the first is kept);</li>
     * <li>the order of the token is not guaranteed, so the pools are sorted: "/" first, then the teams by name.</li>
     * </ul>
     *
     * @param claimValue the value of the claim; anything but the expected object gives no pool
     */
    public static PoolReading read(Object claimValue) {
        List<Pool> pools = new ArrayList<>();
        List<SkippedPool> skipped = new ArrayList<>();
        if (claimValue instanceof Map<?, ?> map && map.get("quotas") instanceof Collection<?> entries) {
            Set<String> seen = new HashSet<>();
            for (Object entry : entries) {
                if (!(entry instanceof Map<?, ?> fields)) {
                    skipped.add(new SkippedPool(null, SkipReason.NOT_AN_OBJECT));
                    continue;
                }
                if (!(fields.get("pool") instanceof CharSequence poolName) || poolName.length() == 0) {
                    skipped.add(new SkippedPool(null, SkipReason.NO_POOL_NAME));
                    continue;
                }
                String name = poolName.toString();
                if (!seen.add(name)) {
                    continue;
                }
                Long quota = readQuota(fields.get("quota"));
                if (quota == null) {
                    skipped.add(new SkippedPool(name, SkipReason.NO_QUOTA));
                    continue;
                }
                Cycle cycle = Cycle.read(fields.get("cycle")).orElse(null);
                if (cycle == null) {
                    skipped.add(new SkippedPool(name, SkipReason.UNKNOWN_CYCLE));
                    continue;
                }
                pools.add(new Pool(name, quota, Limit.read(fields.get("limit")), cycle));
            }
        }
        pools.sort(Comparator.comparing((Pool pool) -> !pool.isOrganisationPool()).thenComparing(Pool::name));
        return new PoolReading(pools, skipped);
    }

    /** A positive integral JSON number (200 or 200.0), otherwise null. */
    private static Long readQuota(Object value) {
        if (!(value instanceof Number number)) {
            return null;
        }
        try {
            long quota = new BigDecimal(number.toString()).longValueExact();
            return quota > 0 ? quota : null;
        } catch (ArithmeticException | NumberFormatException e) {
            return null;
        }
    }
}
