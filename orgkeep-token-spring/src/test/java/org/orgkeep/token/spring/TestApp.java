package org.orgkeep.token.spring;

import org.orgkeep.token.OrgkeepToken;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

/** A small API of the catalog prod, secured as the README says an application does. */
@Configuration
@EnableWebMvc
@EnableWebSecurity
@EnableMethodSecurity
@Import({OrgkeepTokenAutoConfiguration.class, TestApp.Probe.class})
class TestApp {

    @Bean
    SecurityFilterChain chain(HttpSecurity http, LightweightTokenResolver resolver) throws Exception {
        return http
                .authorizeHttpRequests(requests -> requests.anyRequest().authenticated())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(csrf -> csrf.disable())
                .oauth2ResourceServer(server -> server.authenticationManagerResolver(resolver))
                .build();
    }

    @Bean
    JwtDecoder jwtDecoder() {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(TestKeys.PUBLIC).build();
        decoder.setJwtValidator(OrgkeepJwtValidators.forCatalog(TestKeys.ISSUER, "prod"));
        return decoder;
    }

    @RestController
    static class Probe {
        @GetMapping("/search")
        @RequiresFeature("billing:search")
        String search() {
            return "search";
        }

        @GetMapping("/shop")
        @RequiresProduct("shop-repository")
        String shop() {
            return "shop";
        }

        @GetMapping("/me")
        String me(OrgkeepToken token, Authentication authentication) {
            return token.organisation().orElse("-") + " "
                    + (SpringOrgkeepTokens.introspected(authentication) ? "introspected" : "jwt") + " "
                    + token.catalog("prod").roles();
        }
    }
}
