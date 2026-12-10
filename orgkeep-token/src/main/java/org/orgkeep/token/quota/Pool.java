package org.orgkeep.token.quota;

/**
 * A pool of a quota claim: a quota shared by the members of the organisation ("/") or of a team ("/sales").
 *
 * @param name  the pool: "/" for the organisation, "/team" for a team
 * @param quota the number of calls of a cycle
 * @param limit what happens when the pool is full
 * @param cycle when the counter starts again
 */
public record Pool(String name, long quota, Limit limit, Cycle cycle) {

    /** The name of the pool of the organisation. */
    public static final String ORGANISATION = "/";

    /** Tells whether this is the pool of the organisation ("/"). */
    public boolean isOrganisationPool() {
        return ORGANISATION.equals(name);
    }
}
