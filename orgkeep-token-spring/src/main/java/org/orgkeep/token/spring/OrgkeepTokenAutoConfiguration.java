package org.orgkeep.token.spring;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.orgkeep.token.quota.CounterStore;
import org.orgkeep.token.quota.InMemoryCounterStore;
import org.orgkeep.token.quota.QuotaCounter;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Role;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.core.env.Environment;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.core.annotation.AnnotationTemplateExpressionDefaults;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2AuthenticatedPrincipal;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.JwtValidationException;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationProvider;
import org.springframework.security.oauth2.server.resource.authentication.OpaqueTokenAuthenticationProvider;
import org.springframework.security.oauth2.server.resource.introspection.BadOpaqueTokenException;
import org.springframework.security.oauth2.server.resource.introspection.OAuth2IntrospectionAuthenticatedPrincipal;
import org.springframework.security.oauth2.server.resource.introspection.OAuth2IntrospectionException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.security.oauth2.server.resource.introspection.OpaqueTokenIntrospector;
import org.springframework.security.oauth2.server.resource.introspection.SpringOpaqueTokenIntrospector;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.time.Clock;
import java.util.List;

/**
 * Active when {@code orgkeep.token.catalog} is set. Every bean can be replaced by one of the application.
 * <p>
 * Spring Boot does not let a library change the {@code SecurityFilterChain} of the application: the application wires
 * the resolver in one line, {@code .oauth2ResourceServer(s -> s.authenticationManagerResolver(lightweightTokenResolver))}.
 * Without that line, the JWT path still works (the resource server of Spring Boot, with our converter and validators)
 * and a lightweight token gets a {@code 401}: safe by default.
 */
@AutoConfiguration(beforeName = "org.springframework.boot.security.oauth2.server.resource.autoconfigure.OAuth2ResourceServerAutoConfiguration")
@ConditionalOnClass({JwtDecoder.class, OpaqueTokenIntrospector.class})
@ConditionalOnProperty(prefix = "orgkeep.token", name = "catalog")
@EnableConfigurationProperties(OrgkeepTokenProperties.class)
public class OrgkeepTokenAutoConfiguration {
    private static final Log log = LogFactory.getLog(OrgkeepTokenAutoConfiguration.class);
    private static final String ISSUER_URI = "spring.security.oauth2.resourceserver.jwt.issuer-uri";
    private static final String INTROSPECTION_PATH = "/protocol/openid-connect/token/introspect";
    // What the caller reads in WWW-Authenticate: never the answer of Keycloak, which the operator finds in the log.
    private static final String NOT_ACTIVE = "token is not active";
    private static final String NOT_ACCEPTED = "lightweight tokens are not accepted";

    @Bean
    @ConditionalOnMissingBean
    CatalogAuthoritiesConverter catalogAuthoritiesConverter(OrgkeepTokenProperties properties) {
        return new CatalogAuthoritiesConverter(properties.catalog());
    }

    /** Used by the resource server of Spring Boot and by the resolver below. */
    @Bean
    @ConditionalOnMissingBean(JwtAuthenticationConverter.class)
    JwtAuthenticationConverter orgkeepJwtAuthenticationConverter(CatalogAuthoritiesConverter authorities) {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> authorities.convert(jwt.getClaims()));
        return converter;
    }

    /** Spring Boot adds the validators of the context to the {@code JwtDecoder} it builds. */
    @Bean
    @ConditionalOnMissingBean(name = "orgkeepAudienceValidator")
    OAuth2TokenValidator<Jwt> orgkeepAudienceValidator(OrgkeepTokenProperties properties) {
        return OrgkeepJwtValidators.audience(properties.catalog());
    }

    @Bean
    @ConditionalOnMissingBean(name = "orgkeepNotLightweightValidator")
    OAuth2TokenValidator<Jwt> orgkeepNotLightweightValidator() {
        return OrgkeepJwtValidators.notLightweight();
    }

    @Bean
    @ConditionalOnMissingBean
    LightweightTokenResolver lightweightTokenResolver(OrgkeepTokenProperties properties, Environment environment,
                                                      ObjectProvider<JwtDecoder> decoder,
                                                      JwtAuthenticationConverter converter,
                                                      CatalogAuthoritiesConverter authorities) {
        // the decoder of the application is looked up at the first call: an application that never uses the resolver
        // does not need one
        // Whatever decoder the application supplies, the audience and the marker are checked on the decoded token:
        // an application with its own JwtDecoder bean does not get the validators of the context.
        OAuth2TokenValidator<Jwt> validator = new DelegatingOAuth2TokenValidator<>(
                OrgkeepJwtValidators.audience(properties.catalog()), OrgkeepJwtValidators.notLightweight());
        JwtAuthenticationProvider provider = new JwtAuthenticationProvider(token -> {
            Jwt jwt = decoder.getObject().decode(token);
            OAuth2TokenValidatorResult result = validator.validate(jwt);
            if (result.hasErrors()) {
                throw new JwtValidationException("The token is not valid for the catalog", result.getErrors());
            }
            return jwt;
        });
        provider.setJwtAuthenticationConverter(converter);
        return new LightweightTokenResolver(introspectionManager(properties, environment, authorities),
                new ProviderManager(provider));
    }

    private AuthenticationManager introspectionManager(OrgkeepTokenProperties properties, Environment environment,
                                                       CatalogAuthoritiesConverter authorities) {
        OrgkeepTokenProperties.Introspection settings = properties.introspection();
        String secret = settings.clientSecret();
        if (secret == null || secret.isBlank()) {
            log.warn("No orgkeep.token.introspection.client-secret for the catalog " + properties.catalog()
                    + ": the lightweight tokens will be refused (401)");
            return refuseLightweight();
        }
        String uri = settings.uri();
        if (uri == null || uri.isBlank()) {
            String issuer = environment.getProperty(ISSUER_URI);
            if (issuer == null || issuer.isBlank()) {
                log.warn("Neither orgkeep.token.introspection.uri nor " + ISSUER_URI
                        + " is set: the lightweight tokens will be refused (401)");
                return refuseLightweight();
            }
            uri = issuer.replaceAll("/+$", "") + INTROSPECTION_PATH;
        }
        String clientId = settings.clientId() == null || settings.clientId().isBlank()
                ? properties.catalog() : settings.clientId();
        OpaqueTokenIntrospector keycloak = SpringOpaqueTokenIntrospector.withIntrospectionUri(uri)
                .clientId(clientId)
                .clientSecret(secret)
                .build();
        // The authorities are read from the answer (the roles of the catalog), before it is cached. Any answer other
        // than 200 (a member who left the organisation: 400) or "active": false is a 401. Spring Security would turn a
        // 400 into an AuthenticationServiceException, which its filter rethrows (a 500): a refused token is not a
        // server error. Keycloak unreachable (no answer at all) stays an error of the server.
        OpaqueTokenIntrospector withAuthorities = token -> {
            OAuth2AuthenticatedPrincipal principal;
            try {
                principal = keycloak.introspect(token);
            } catch (OAuth2IntrospectionException e) {
                if (e.getCause() instanceof RestClientResponseException) {
                    log.warn("Keycloak refused the introspection (wrong catalog client secret, or a token that is not "
                            + "valid for the catalog): " + e.getCause().getMessage());
                    throw new BadOpaqueTokenException(NOT_ACTIVE, e);
                }
                throw e;
            }
            return new OAuth2IntrospectionAuthenticatedPrincipal(principal.getName(), principal.getAttributes(),
                    authorities.convert(principal.getAttributes()));
        };
        OrgkeepTokenProperties.Cache cache = settings.cache();
        return new ProviderManager(new OpaqueTokenAuthenticationProvider(
                new CachingOpaqueTokenIntrospector(withAuthorities, cache.maxSize(), cache.maxTtl())));
    }

    private static AuthenticationManager refuseLightweight() {
        return authentication -> {
            throw new InvalidBearerTokenException(NOT_ACCEPTED);
        };
    }

    @Bean
    @ConditionalOnMissingBean
    CounterStore counterStore() {
        log.warn("The quota counters are in memory, per instance: with several instances of the API, each one counts "
                + "on its own. Declare a CounterStore bean (shared store) to count across instances.");
        return new InMemoryCounterStore();
    }

    @Bean
    @ConditionalOnMissingBean
    QuotaCounter quotaCounter(CounterStore store, ObjectProvider<Clock> clock, OrgkeepTokenProperties properties) {
        return new QuotaCounter(store, clock.getIfAvailable(Clock::systemUTC), properties.quota().skippedPools());
    }

    /** What makes {@code @RequiresFeature("x")} work: the {value} of the annotation is put in its {@code @PreAuthorize}. */
    @Bean
    @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
    @ConditionalOnMissingBean
    static AnnotationTemplateExpressionDefaults orgkeepTemplateDefaults() {
        return new AnnotationTemplateExpressionDefaults();
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(WebMvcConfigurer.class)
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    static class ArgumentResolverConfiguration implements WebMvcConfigurer {
        @Override
        public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
            resolvers.add(new OrgkeepTokenArgumentResolver());
        }
    }
}
