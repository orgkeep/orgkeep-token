package org.orgkeep.token.spring;

import com.nimbusds.jwt.JWTParser;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Real signed tokens through the whole chain (resolver, decoder, introspection against a small fake Keycloak,
 * authorities, method security), without Keycloak.
 */
@ExtendWith(OutputCaptureExtension.class)
@SpringJUnitWebConfig(TestApp.class)
@TestPropertySource(properties = {
        "orgkeep.token.catalog=prod",
        "orgkeep.token.introspection.client-secret=s3cret"})
class LightweightEndToEndTest {
    private static HttpServer keycloak;
    private static final AtomicInteger INTROSPECTIONS = new AtomicInteger();
    private static final AtomicReference<String> LAST_AUTHORIZATION = new AtomicReference<>();

    @BeforeAll
    static void startKeycloak() throws IOException {
        keycloak = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        keycloak.createContext("/realms/demo/protocol/openid-connect/token/introspect", exchange -> {
            INTROSPECTIONS.incrementAndGet();
            LAST_AUTHORIZATION.set(exchange.getRequestHeaders().getFirst("Authorization"));
            String form = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            String token = java.net.URLDecoder.decode(form.replaceFirst(".*token=([^&]*).*", "$1"), StandardCharsets.UTF_8);
            String subject;
            try {
                subject = JWTParser.parse(token).getJWTClaimsSet().getSubject();
            } catch (Exception e) {
                subject = "";
            }
            int status = 200;
            String body = switch (subject) {
                case "paul" -> "{\"active\":true,\"exp\":" + Instant.now().plusSeconds(600).getEpochSecond()
                        + ",\"sub\":\"paul\",\"iss\":\"" + TestKeys.ISSUER + "\",\"aud\":[\"prod\"],"
                        + "\"organization\":[\"acme\"],\"resource_access\":{\"prod\":{\"roles\":[\"billing:search\"]}}}";
                case "gone" -> "{\"active\":false}";
                case "wrong-secret" -> {
                    status = 401;
                    yield "{\"error\":\"unauthorized_client\",\"detail\":\"leaky-detail\"}";
                }
                default -> {
                    status = 400;
                    yield "{\"error\":\"invalid_request\"}";
                }
            };
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        keycloak.start();
    }

    @AfterAll
    static void stopKeycloak() {
        keycloak.stop(0);
    }

    @DynamicPropertySource
    static void introspectionUri(DynamicPropertyRegistry registry) {
        // the issuer-uri of the application, from which the introspection endpoint is derived (the port is only known
        // once the fake Keycloak is up, and the tokens carry TestKeys.ISSUER: the decoder of TestApp does not call it)
        registry.add("orgkeep.token.introspection.uri", () -> "http://localhost:" + keycloak.getAddress().getPort()
                + "/realms/demo/protocol/openid-connect/token/introspect");
    }

    @Autowired
    WebApplicationContext context;
    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        INTROSPECTIONS.set(0);
    }

    private static String bearer(Map<String, Object> claims) {
        return "Bearer " + TestKeys.sign(claims);
    }

    private static Map<String, Object> lightweight(String subject) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("iss", TestKeys.ISSUER);
        claims.put("sub", subject);
        claims.put("exp", Instant.now().plusSeconds(3600).getEpochSecond());
        claims.put("lightweight", true);
        return claims;
    }

    @Test
    void aFullTokenIsVerifiedOfflineWithoutCallingKeycloak() throws Exception {
        mvc.perform(get("/me").header("Authorization", bearer(TestKeys.claims("paul"))))
                .andExpect(status().isOk())
                .andExpect(content().string("acme jwt [billing:search, shop-repository]"));
        mvc.perform(get("/search").header("Authorization", bearer(TestKeys.claims("paul")))).andExpect(status().isOk());
        assertThat(INTROSPECTIONS).hasValue(0);
    }

    @Test
    void aFullTokenWithoutTheCatalogIsRefused() throws Exception {
        Map<String, Object> claims = TestKeys.claims("paul");
        claims.put("aud", List.of("sandbox"));
        mvc.perform(get("/me").header("Authorization", bearer(claims))).andExpect(status().isUnauthorized());
    }

    @Test
    void aLightweightTokenIsIntrospectedAndTheAnswerIsCached() throws Exception {
        String authorization = bearer(lightweight("paul"));
        mvc.perform(get("/me").header("Authorization", authorization))
                .andExpect(status().isOk())
                .andExpect(content().string("acme introspected [billing:search]"));
        mvc.perform(get("/search").header("Authorization", authorization)).andExpect(status().isOk());
        mvc.perform(get("/shop").header("Authorization", authorization)).andExpect(status().isForbidden());
        assertThat(INTROSPECTIONS).hasValue(1);
        assertThat(LAST_AUTHORIZATION.get()).isEqualTo("Basic "
                + Base64.getEncoder().encodeToString("prod:s3cret".getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void anInactiveOrRefusedIntrospectionIs401AndNeverCached() throws Exception {
        for (String subject : List.of("gone", "left-the-organisation")) {
            String authorization = bearer(lightweight(subject));
            mvc.perform(get("/me").header("Authorization", authorization)).andExpect(status().isUnauthorized());
            mvc.perform(get("/me").header("Authorization", authorization)).andExpect(status().isUnauthorized());
        }
        assertThat(INTROSPECTIONS).hasValue(4);
    }

    @Test
    void theAnswerOfKeycloakIsLoggedAndNeverSentToTheCaller(CapturedOutput output) throws Exception {
        for (String subject : List.of("wrong-secret", "left-the-organisation")) {
            mvc.perform(get("/me").header("Authorization", bearer(lightweight(subject))))
                    .andExpect(status().isUnauthorized())
                    .andExpect(header().string("WWW-Authenticate",
                            org.hamcrest.Matchers.containsString("error_description=\"token is not active\"")))
                    .andExpect(header().string("WWW-Authenticate", org.hamcrest.Matchers.not(
                            org.hamcrest.Matchers.containsString("Unauthorized"))));
        }
        assertThat(output).contains("Keycloak refused the introspection").contains("401 Unauthorized").contains("400 Bad Request");
    }

    @Test
    void aMarkedTokenNeverPassesOnItsOwnEmptyClaims() throws Exception {
        // the decoder alone (an application that does not wire the resolver) refuses it too
        org.springframework.security.oauth2.jwt.JwtDecoder decoder = context.getBean(org.springframework.security.oauth2.jwt.JwtDecoder.class);
        Map<String, Object> claims = lightweight("paul");
        claims.put("aud", List.of("prod"));
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> decoder.decode(TestKeys.sign(claims)))
                .hasMessageContaining("token must be introspected");
    }
}
