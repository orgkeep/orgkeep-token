package org.orgkeep.token.quota;

import java.time.Duration;
import java.util.List;

/**
 * The result of {@link QuotaCounter#consume}.
 *
 * @param outcome      what happened
 * @param organisation the organisation of the call; null when the token has none
 * @param pools        the usage of every counted pool, after the increment ({@code COUNTED}) or unchanged
 *                     ({@code QUOTA_EXCEEDED}); empty otherwise
 * @param fullPools    the hard pools that are full; empty unless {@code QUOTA_EXCEEDED}
 * @param skipped      the pools that could not be read (ignored or not, see {@link SkippedPools})
 * @param retryAfter   the time until the longest of the full pools starts again; zero unless {@code QUOTA_EXCEEDED}
 */
public record Consumption(Outcome outcome, String organisation, List<PoolUsage> pools, List<String> fullPools,
                          List<SkippedPool> skipped, Duration retryAfter) {

    /** Copies the lists. */
    public Consumption {
        pools = List.copyOf(pools);
        fullPools = List.copyOf(fullPools);
        skipped = List.copyOf(skipped);
    }

    /** Tells whether the call may go on: {@code COUNTED} or {@code NOT_METERED}. */
    public boolean allowed() {
        return outcome == Outcome.COUNTED || outcome == Outcome.NOT_METERED;
    }

    /** The {@code Retry-After} of a refusal, in seconds; 0 when the call is allowed. */
    public long retryAfterSeconds() {
        return retryAfter.getSeconds();
    }
}
