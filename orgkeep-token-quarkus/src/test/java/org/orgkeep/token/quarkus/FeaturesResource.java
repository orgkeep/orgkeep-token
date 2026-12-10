package org.orgkeep.token.quarkus;

import io.quarkus.security.Authenticated;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import org.orgkeep.token.quota.CounterStore;

/** The test API: one endpoint per annotation, and one that shows the token. */
@Path("/test")
public class FeaturesResource {
    private final CurrentOrgkeepToken current;
    private final CounterStore store;

    public FeaturesResource(CurrentOrgkeepToken current, CounterStore store) {
        this.current = current;
        this.store = store;
    }

    @GET
    @Path("/feature")
    @RequiresFeature("billing:search")
    public String feature() {
        return "feature";
    }

    @GET
    @Path("/product")
    @RequiresProduct("billing")
    public String product() {
        return "product";
    }

    @GET
    @Path("/token")
    @Authenticated
    public String token() {
        return current.get().organisation().orElse("-") + " " + current.get().catalog("prod").roles()
                + " " + current.introspected();
    }

    /** No @Authenticated: an anonymous caller reaches the method, and CurrentOrgkeepToken refuses it. */
    @GET
    @Path("/token-open")
    public String tokenOpen() {
        return current.get().organisation().orElse("-");
    }

    @GET
    @Path("/store")
    public String store() {
        return store.getClass().getSimpleName();
    }
}
