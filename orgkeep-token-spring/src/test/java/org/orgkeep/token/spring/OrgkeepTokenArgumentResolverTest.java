package org.orgkeep.token.spring;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;
import java.util.Map;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.opaqueToken;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringJUnitWebConfig(TestApp.class)
@TestPropertySource(properties = "orgkeep.token.catalog=prod")
class OrgkeepTokenArgumentResolverTest {
    @Autowired
    WebApplicationContext context;
    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    private static final Map<String, Object> ACCESS = Map.of("prod", Map.of("roles", List.of("billing:search")));

    @Test
    void theParameterIsFilledForAJwt() throws Exception {
        mvc.perform(get("/me").with(jwt().jwt(jwt -> jwt
                        .claim("organization", List.of("acme")).claim("resource_access", ACCESS))))
                .andExpect(status().isOk())
                .andExpect(content().string("acme jwt [billing:search]"));
    }

    @Test
    void theParameterIsFilledForAnIntrospectedToken() throws Exception {
        mvc.perform(get("/me").with(opaqueToken().attributes(attributes -> {
                    attributes.put("organization", List.of("globex"));
                    attributes.put("resource_access", ACCESS);
                })))
                .andExpect(status().isOk())
                .andExpect(content().string("globex introspected [billing:search]"));
    }

    @Test
    void anAnonymousCallIs401NotAServerError() throws Exception {
        mvc.perform(get("/me").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                        .anonymous()))
                .andExpect(status().isUnauthorized());
    }
}
