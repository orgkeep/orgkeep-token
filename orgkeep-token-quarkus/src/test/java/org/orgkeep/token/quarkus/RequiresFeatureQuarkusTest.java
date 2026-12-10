package org.orgkeep.token.quarkus;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.security.TestSecurity;
import io.quarkus.test.security.oidc.Claim;
import io.quarkus.test.security.oidc.ClaimType;
import io.quarkus.test.security.oidc.OidcSecurity;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;
import org.orgkeep.token.quota.CounterStore;
import org.orgkeep.token.quota.QuotaCounter;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;

/** The library inside a running Quarkus: discovery of the beans, the interceptors and the augmentor. */
@QuarkusTest
class RequiresFeatureQuarkusTest {
    private static final String ACCESS = "{\"prod\":{\"roles\":[\"billing\",\"billing:search\"]}}";
    private static final String OTHER_CATALOG = "{\"other\":{\"roles\":[\"billing:search\"]}}";

    @Inject
    CounterStore store;
    @Inject
    QuotaCounter counter;

    @Test
    void anonymousGets401() {
        given().get("/test/feature").then().statusCode(401);
        given().get("/test/product").then().statusCode(401);
    }

    @Test
    void currentTokenOfAnAnonymousCallerIs401() {
        given().get("/test/token-open").then().statusCode(401);
    }

    @Test
    @TestSecurity(user = "paul", augmentors = CatalogRolesAugmentor.class)
    @OidcSecurity(claims = @Claim(key = "resource_access", value = OTHER_CATALOG, type = ClaimType.JSON_OBJECT))
    void roleOfAnotherCatalogGets403() {
        given().get("/test/feature").then().statusCode(403);
        given().get("/test/product").then().statusCode(403);
    }

    @Test
    @TestSecurity(user = "paul", augmentors = CatalogRolesAugmentor.class)
    @OidcSecurity(claims = @Claim(key = "resource_access", value = ACCESS, type = ClaimType.JSON_OBJECT))
    void callerWithTheRolesGets200() {
        given().get("/test/feature").then().statusCode(200).body(is("feature"));
        given().get("/test/product").then().statusCode(200).body(is("product"));
    }

    @Test
    @TestSecurity(user = "paul", augmentors = CatalogRolesAugmentor.class)
    @OidcSecurity(claims = {
            @Claim(key = "organization", value = "[\"acme\"]", type = ClaimType.JSON_ARRAY),
            @Claim(key = "resource_access", value = ACCESS, type = ClaimType.JSON_OBJECT)})
    void currentTokenReturnsTheClaims() {
        given().get("/test/token").then().statusCode(200)
                .body(containsString("acme")).body(containsString("billing:search")).body(containsString("false"));
    }

    @Test
    void defaultCounterStoreIsInMemoryAndTheCounterIsProduced() {
        assertThat(store.getClass().getSimpleName()).contains("InMemoryCounterStore");
        assertThat(counter).isNotNull();
    }
}
