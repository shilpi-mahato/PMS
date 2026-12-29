package com.pms.performance_management_system.user_management;

import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.pms.performance_management_system.common.exception_handling.GlobalExceptionHandler;
import com.pms.performance_management_system.user_management.controller.UserAdministrationController;
import com.pms.performance_management_system.user_management.service.UserAdministrationService;
import java.time.Clock;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(UserAdministrationController.class)
@Import({
        UserAdministrationController.class,
        GlobalExceptionHandler.class,
        UserAdministrationControllerTest.TestSecurityConfig.class
})
class UserAdministrationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserAdministrationService users;

    @TestConfiguration
    @EnableMethodSecurity
    static class TestSecurityConfig {

        @Bean
        SecurityFilterChain testSecurityFilterChain(HttpSecurity http) throws Exception {
            return http
                    .csrf(csrf -> csrf.disable())
                    .exceptionHandling(exceptions -> exceptions
                            .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                    .authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
                    .build();
        }

        @Bean
        Clock clock() {
            return Clock.systemUTC();
        }
    }

    @Test
    void accountAdministrationRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/users/roles"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(authorities = "EMPLOYEE:VIEW")
    void accountAdministrationRequiresTheDedicatedPermission() throws Exception {
        mockMvc.perform(get("/api/v1/users/roles"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(authorities = "USER_ADMIN:VIEW")
    void deniesUserAdminPermissionHolderWithoutHrAdminRole() throws Exception {
        mockMvc.perform(get("/api/v1/users/roles"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(authorities = {"HR_ADMIN", "USER_ADMIN:VIEW"})
    void hrAdminWithUserAdminPermissionCanReadRoles() throws Exception {
        mockMvc.perform(get("/api/v1/users/roles"))
                .andExpect(status().isOk());

        verify(users).roles();
    }
}
