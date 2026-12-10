package org.orgkeep.token.spring;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.orgkeep.token.quota.CounterStore;
import org.orgkeep.token.quota.InMemoryCounterStore;
import org.orgkeep.token.quota.QuotaCounter;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidationException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

@ExtendWith(OutputCaptureExtension.class)
class OrgkeepTokenAutoConfigurationTest {
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(OrgkeepTokenAutoConfiguration.class));

    @Test
    void withoutACatalogNothingIsConfigured() {
        runner.run(context -> {
            assertThat(context).doesNotHaveBean(LightweightTokenResolver.class);
            assertThat(context).doesNotHaveBean(QuotaCounter.class);
            assertThat(context).doesNotHaveBean(CatalogAuthoritiesConverter.class);
        });
    }

    @Test
    void withACatalogEveryBeanIsThere() {
        runner.withPropertyValues("orgkeep.token.catalog=prod").run(context -> {
            assertThat(context).hasSingleBean(CatalogAuthoritiesConverter.class);
            assertThat(context).hasSingleBean(JwtAuthenticationConverter.class);
            assertThat(context).hasSingleBean(LightweightTokenResolver.class);
            assertThat(context).hasSingleBean(CounterStore.class);
            assertThat(context).hasSingleBean(QuotaCounter.class);
            assertThat(context).hasBean("orgkeepAudienceValidator");
            assertThat(context).hasBean("orgkeepNotLightweightValidator");
            assertThat(context.getBean(OrgkeepTokenProperties.class).introspection().cache().maxSize()).isEqualTo(10000);
        });
    }

    @Test
    void anApplicationBeanOfTheSameTypeWins() {
        CounterStore store = new InMemoryCounterStore();
        QuotaCounter counter = mock(QuotaCounter.class);
        runner.withPropertyValues("orgkeep.token.catalog=prod")
                .withBean("myStore", CounterStore.class, () -> store)
                .withBean("myCounter", QuotaCounter.class, () -> counter)
                .run(context -> {
                    assertThat(context).hasSingleBean(CounterStore.class).getBean(CounterStore.class).isSameAs(store);
                    assertThat(context).hasSingleBean(QuotaCounter.class).getBean(QuotaCounter.class).isSameAs(counter);
                });
    }

    @Test
    void warnsWithoutClientSecretAndNotWithOne(CapturedOutput output) {
        runner.withPropertyValues("orgkeep.token.catalog=prod").run(context -> assertThat(context).hasNotFailed());
        assertThat(output).contains("No orgkeep.token.introspection.client-secret for the catalog prod");

        runner.withPropertyValues("orgkeep.token.catalog=other", "orgkeep.token.introspection.client-secret=s",
                        "orgkeep.token.introspection.uri=http://localhost:1/introspect")
                .run(context -> assertThat(context).hasNotFailed());
        assertThat(output).doesNotContain("No orgkeep.token.introspection.client-secret for the catalog other");
    }

    @Test
    void warnsThatTheInMemoryStoreIsPerInstance(CapturedOutput output) {
        runner.withPropertyValues("orgkeep.token.catalog=prod").run(context -> assertThat(context).hasNotFailed());
        assertThat(output).contains("in memory, per instance");
    }

    /** Spring Boot builds its JwtDecoder with the validators of the context (point to check 1 of the spec). */
    @Test
    void theDecoderOfSpringBootUsesOurValidators(@TempDir Path dir) throws Exception {
        Path pem = dir.resolve("public.pem");
        Files.writeString(pem, "-----BEGIN PUBLIC KEY-----\n"
                + Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(TestKeys.PUBLIC.getEncoded())
                + "\n-----END PUBLIC KEY-----\n");
        runner.withConfiguration(AutoConfigurations.of(
                        org.springframework.boot.security.oauth2.server.resource.autoconfigure.OAuth2ResourceServerAutoConfiguration.class))
                .withPropertyValues("orgkeep.token.catalog=prod",
                        "spring.security.oauth2.resourceserver.jwt.public-key-location=file:" + pem)
                .run(context -> {
                    JwtDecoder decoder = context.getBean(JwtDecoder.class);
                    Jwt jwt = decoder.decode(TestKeys.sign(TestKeys.claims("paul")));
                    assertThat(jwt.getSubject()).isEqualTo("paul");

                    Map<String, Object> noAudience = new HashMap<>(TestKeys.claims("paul"));
                    noAudience.put("aud", java.util.List.of("sandbox"));
                    assertThatThrownBy(() -> decoder.decode(TestKeys.sign(noAudience)))
                            .isInstanceOf(JwtValidationException.class);

                    Map<String, Object> marked = new HashMap<>(TestKeys.claims("paul"));
                    marked.put("lightweight", true);
                    assertThatThrownBy(() -> decoder.decode(TestKeys.sign(marked)))
                            .isInstanceOf(JwtValidationException.class).hasMessageContaining("token must be introspected");
                });
    }

    /** An application with its own JwtDecoder (no validator of the context) still gets the audience and the marker. */
    @Test
    void theResolverChecksTheCatalogWhateverTheDecoderIs() {
        JwtDecoder own = org.springframework.security.oauth2.jwt.NimbusJwtDecoder.withPublicKey(TestKeys.PUBLIC).build();
        runner.withPropertyValues("orgkeep.token.catalog=prod")
                .withBean("ownDecoder", JwtDecoder.class, () -> own)
                .run(context -> {
                    LightweightTokenResolver resolver = context.getBean(LightweightTokenResolver.class);
                    var jwtManager = resolver.resolve(request(TestKeys.sign(TestKeys.claims("paul"))));
                    var authentication = jwtManager.authenticate(
                            new org.springframework.security.oauth2.server.resource.authentication.BearerTokenAuthenticationToken(
                                    TestKeys.sign(TestKeys.claims("paul"))));
                    assertThat(authentication.isAuthenticated()).isTrue();

                    Map<String, Object> otherCatalog = new HashMap<>(TestKeys.claims("paul"));
                    otherCatalog.put("aud", java.util.List.of("sandbox"));
                    assertThatThrownBy(() -> jwtManager.authenticate(
                            new org.springframework.security.oauth2.server.resource.authentication.BearerTokenAuthenticationToken(
                                    TestKeys.sign(otherCatalog))))
                            .isInstanceOf(org.springframework.security.oauth2.server.resource.InvalidBearerTokenException.class);

                    Map<String, Object> marked = new HashMap<>(TestKeys.claims("paul"));
                    marked.put("lightweight", true);
                    assertThatThrownBy(() -> jwtManager.authenticate(
                            new org.springframework.security.oauth2.server.resource.authentication.BearerTokenAuthenticationToken(
                                    TestKeys.sign(marked))))
                            .isInstanceOf(org.springframework.security.oauth2.server.resource.InvalidBearerTokenException.class);
                });
    }

    private static org.springframework.mock.web.MockHttpServletRequest request(String token) {
        var request = new org.springframework.mock.web.MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + token);
        return request;
    }
}
