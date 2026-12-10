package org.orgkeep.token.spring;

import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.PlainJWT;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.AuthenticationManager;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class LightweightTokenResolverTest {
    private final AuthenticationManager introspection = mock(AuthenticationManager.class);
    private final AuthenticationManager jwt = mock(AuthenticationManager.class);
    private final LightweightTokenResolver resolver = new LightweightTokenResolver(introspection, jwt);

    private AuthenticationManager resolve(String authorization) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        if (authorization != null) {
            request.addHeader("Authorization", authorization);
        }
        return resolver.resolve(request);
    }

    @Test
    void aMarkedTokenGoesToIntrospection() {
        Map<String, Object> claims = new HashMap<>(TestKeys.claims("paul"));
        claims.put("lightweight", true);
        assertThat(resolve("Bearer " + TestKeys.sign(claims))).isSameAs(introspection);
    }

    @Test
    void anUnmarkedTokenGoesToTheJwtManager() {
        assertThat(resolve("Bearer " + TestKeys.sign(TestKeys.claims("paul")))).isSameAs(jwt);
        Map<String, Object> claims = new HashMap<>(TestKeys.claims("paul"));
        claims.put("lightweight", false);
        assertThat(resolve("Bearer " + TestKeys.sign(claims))).isSameAs(jwt);
    }

    @Test
    void aMarkerThatIsNotTrueDoesNotCount() {
        Map<String, Object> claims = new HashMap<>(TestKeys.claims("paul"));
        claims.put("lightweight", "true");
        assertThat(resolve("Bearer " + TestKeys.sign(claims))).isSameAs(jwt);
    }

    @Test
    void malformedOrMissingTokensGoToTheJwtManager() {
        assertThat(resolve("Bearer not-a-jwt")).isSameAs(jwt);
        assertThat(resolve("Bearer ")).isSameAs(jwt);
        assertThat(resolve("Basic abc")).isSameAs(jwt);
        assertThat(resolve(null)).isSameAs(jwt);
    }

    @Test
    void anUnsignedMarkedTokenGoesToIntrospection() throws Exception {
        PlainJWT plain = new PlainJWT(new JWTClaimsSet.Builder().claim("lightweight", true).build());
        assertThat(resolve("Bearer " + plain.serialize())).isSameAs(introspection);
    }

    @Test
    void anEncryptedTokenIsNotMarkedAndGoesToTheJwtManager() {
        // five parts, a header with "enc": it has no readable claims
        String header = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(
                "{\"alg\":\"dir\",\"enc\":\"A128GCM\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        assertThat(resolve("Bearer " + header + "..iv.cipher.tag")).isSameAs(jwt);
    }
}
