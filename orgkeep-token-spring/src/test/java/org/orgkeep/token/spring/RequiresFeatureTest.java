package org.orgkeep.token.spring;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;
import java.util.Map;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringJUnitWebConfig(TestApp.class)
@TestPropertySource(properties = "orgkeep.token.catalog=prod")
class RequiresFeatureTest {
    @Autowired
    WebApplicationContext context;
    @Autowired
    CatalogAuthoritiesConverter authorities;
    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    /** A verified JWT with these roles in resource_access.<catalog>, the authorities computed by our converter. */
    private RequestPostProcessor token(String catalog, String... roles) {
        return jwt().jwt(jwt -> jwt.claim("resource_access", Map.of(catalog, Map.of("roles", List.of(roles)))))
                .authorities(jwt -> authorities.convert(jwt.getClaims()));
    }

    @Test
    void noTokenIs401() throws Exception {
        mvc.perform(get("/search")).andExpect(status().isUnauthorized());
        mvc.perform(get("/shop")).andExpect(status().isUnauthorized());
    }

    @Test
    void withoutTheFeatureIs403AndWithItIs200() throws Exception {
        mvc.perform(get("/search").with(token("prod", "shop-repository"))).andExpect(status().isForbidden());
        mvc.perform(get("/search").with(token("prod", "billing:search")))
                .andExpect(status().isOk()).andExpect(content().string("search"));
    }

    @Test
    void requiresProductLikewise() throws Exception {
        mvc.perform(get("/shop").with(token("prod", "billing:search"))).andExpect(status().isForbidden());
        mvc.perform(get("/shop").with(token("prod", "shop-repository")))
                .andExpect(status().isOk()).andExpect(content().string("shop"));
    }

    @Test
    void aFeatureOfAnotherCatalogIs403() throws Exception {
        mvc.perform(get("/search").with(token("sandbox", "billing:search"))).andExpect(status().isForbidden());
    }
}
