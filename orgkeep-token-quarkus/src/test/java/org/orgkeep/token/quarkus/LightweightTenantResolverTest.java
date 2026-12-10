package org.orgkeep.token.quarkus;

import io.vertx.core.http.HttpServerRequest;
import io.vertx.ext.web.RoutingContext;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;

/** Plain unit tests: the resolver is built by hand, the request is a mock. */
class LightweightTenantResolverTest {
    private final OrgkeepTokenConfig config = Mockito.mock(OrgkeepTokenConfig.class);
    private final LightweightTenantResolver resolver;

    LightweightTenantResolverTest() {
        Mockito.when(config.lightweightTenant()).thenReturn("lightweight");
        resolver = new LightweightTenantResolver(config);
    }

    private static String jwt(String payload) {
        Base64.Encoder encoder = Base64.getUrlEncoder().withoutPadding();
        return encoder.encodeToString("{\"alg\":\"RS256\"}".getBytes(StandardCharsets.UTF_8)) + "."
                + encoder.encodeToString(payload.getBytes(StandardCharsets.UTF_8)) + ".signature";
    }

    private String resolve(String authorization) {
        RoutingContext context = Mockito.mock(RoutingContext.class);
        HttpServerRequest request = Mockito.mock(HttpServerRequest.class);
        Mockito.when(context.request()).thenReturn(request);
        Mockito.when(request.getHeader("Authorization")).thenReturn(authorization);
        return resolver.resolve(context);
    }

    @Test
    void markedTokenGoesToTheLightweightTenant() {
        assertThat(resolve("Bearer " + jwt("{\"lightweight\":true}"))).isEqualTo("lightweight");
    }

    @Test
    void unmarkedTokenGoesToTheDefaultTenant() {
        assertThat(resolve("Bearer " + jwt("{\"sub\":\"paul\"}"))).isNull();
        assertThat(resolve("Bearer " + jwt("{\"lightweight\":false}"))).isNull();
        assertThat(resolve("Bearer " + jwt("{\"lightweight\":\"true\"}"))).isNull();
    }

    @Test
    void malformedTokenGoesToTheDefaultTenant() {
        assertThat(resolve("Bearer not-a-jwt")).isNull();
        assertThat(resolve("Bearer a.!!!.c")).isNull();
        assertThat(resolve("Bearer " + jwt("not json"))).isNull();
    }

    @Test
    void noBearerGoesToTheDefaultTenant() {
        assertThat(resolve(null)).isNull();
        assertThat(resolve("Basic abc")).isNull();
    }
}
