package com.pms.performance_management_system.access_control;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.pms.performance_management_system.access_control.controller.AccessControlController;
import com.pms.performance_management_system.access_control.service.AccessControlService;
import com.pms.performance_management_system.common.configuration.TimeConfig;
import com.pms.performance_management_system.common.exception_handling.GlobalExceptionHandler;
import com.pms.performance_management_system.kpi_management.dto.PageResponse;
import java.util.List;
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

@WebMvcTest(AccessControlController.class)
@Import({
        GlobalExceptionHandler.class,
        AccessControlControllerTest.TestSecurityConfig.class,
        TimeConfig.class
})
class AccessControlControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AccessControlService accessControl;

    @TestConfiguration
    @EnableMethodSecurity(prePostEnabled = true)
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
    }

    @Test
    @WithMockUser(authorities = {"HR_ADMIN", "ACCESS_CONTROL:VIEW"})
    void allowsHrAdminWithAccessControlViewToReadRoles() throws Exception {
        when(accessControl.roles("", 0, 20)).thenReturn(new PageResponse<>(List.of(), 0, 20, 0));

        mockMvc.perform(get("/api/v1/access-control/roles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isArray())
                .andExpect(jsonPath("$.total").value(0));

        verify(accessControl).roles("", 0, 20);
    }

    @Test
    @WithMockUser(authorities = "ACCESS_CONTROL:VIEW")
    void deniesNonHrAdminEvenWhenAccessControlViewIsGranted() throws Exception {
        mockMvc.perform(get("/api/v1/access-control/roles"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(accessControl);
    }

    @Test
    @WithMockUser(authorities = "HR_ADMIN")
    void deniesHrAdminWithoutAccessControlPermission() throws Exception {
        mockMvc.perform(get("/api/v1/access-control/roles"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(accessControl);
    }
}
