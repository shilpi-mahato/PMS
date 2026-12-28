
package com.pms.performance_management_system.common.security;


import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(SecurityAuthenticationIntegrationTest.TestSecurityControllerConfiguration.class)
class SecurityAuthenticationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void shouldReturnStandardJson401WhenJwtIsMissing()
            throws Exception {

        mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON
                ))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value(
                        "Authentication required"
                ))
                .andExpect(jsonPath("$.fieldErrors").isEmpty());
    }

    @Test
    void shouldRequireAuthenticationForNotifications()
            throws Exception {

        mockMvc.perform(get("/api/v1/notifications"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldDenyPasswordChangeOnlyTokenFromNotifications()
            throws Exception {

        mockMvc.perform(
                        get("/api/v1/notifications")
                                .with(jwt().authorities(new SimpleGrantedAuthority(
                                        JwtTokenService.PASSWORD_CHANGE_ONLY
                                )))
                )
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldReturnStandardJson401WhenJwtIsInvalid()
            throws Exception {

        mockMvc.perform(
                        get("/api/v1/auth/me")
                                .header(
                                        "Authorization",
                                        "Bearer invalid.jwt.token"
                                )
                )
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON
                ))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value(
                        "Authentication required"
                ))
                .andExpect(jsonPath("$.fieldErrors").isEmpty());
    }

    @Test
    void shouldNotRequireAuthenticationForLoginEndpoint()
            throws Exception {

        mockMvc.perform(
                        post("/api/v1/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{}")
                )
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturn403WhenAuthenticatedUserLacksRequiredAuthority()
            throws Exception {

        mockMvc.perform(
                        get("/test/security/permission")
                                .with(jwt().authorities(
                                        new SimpleGrantedAuthority("SCOPE_read")
                                ))
                )
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON
                ))
                .andExpect(header().string(
                        "Cache-Control",
                        org.hamcrest.Matchers.containsString("no-store")
                ))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.code").value("FORBIDDEN"))
                .andExpect(jsonPath("$.message").value("Access denied"))
                .andExpect(jsonPath("$.fieldErrors").isEmpty());
    }

    @Test
    void shouldAllowAuthenticatedUserWithRequiredAuthority()
            throws Exception {

        mockMvc.perform(
                        get("/test/security/permission")
                                .with(jwt().authorities(
                                        new SimpleGrantedAuthority(
                                                "PMS_TEST_ACCESS"
                                        )
                                ))
                )
                .andExpect(status().isOk())
                .andExpect(content().string("authorized"));
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class TestSecurityControllerConfiguration {

        @Bean
        TestOnlySecuredController testOnlySecuredController() {
            return new TestOnlySecuredController();
        }
    }

    @RestController
    static class TestOnlySecuredController {

        @GetMapping("/test/security/permission")
        @PreAuthorize("hasAuthority('PMS_TEST_ACCESS')")
        public String securedEndpoint() {
            return "authorized";
        }
    }
}
