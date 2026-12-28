package com.pms.performance_management_system.appraisal.controller;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.pms.performance_management_system.appraisal.service.CycleOperationsService;
import com.pms.performance_management_system.appraisal.service.LaunchService;
import com.pms.performance_management_system.appraisal.service.ReviewerService;
import com.pms.performance_management_system.common.configuration.TimeConfig;
import com.pms.performance_management_system.common.exception_handling.ConflictException;
import com.pms.performance_management_system.common.exception_handling.GlobalExceptionHandler;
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

@WebMvcTest(CycleOperationsController.class)
@Import({
        GlobalExceptionHandler.class,
        CycleOperationsControllerTest.TestSecurityConfig.class,
        TimeConfig.class
})
class CycleOperationsControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private LaunchService launchService;

    @MockitoBean
    private ReviewerService reviewers;

    @MockitoBean
    private CycleOperationsService operations;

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
    @WithMockUser(authorities = "CYCLES:VIEW")
    void rejectsReleaseWithoutReleaseAuthority() throws Exception {
        mockMvc.perform(post("/api/v1/cycles/5/release"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(operations);
    }

    @Test
    @WithMockUser(authorities = "CYCLES:RELEASE")
    void incompleteReviewsReturnConflictEvenWhenLegacyBypassQueryIsSent() throws Exception {
        doThrow(new ConflictException(
                "INCOMPLETE_REVIEWS",
                "Cannot release this cycle: EMP001 has an incomplete L3 Review."
        )).when(operations).release(5L);

        mockMvc.perform(post("/api/v1/cycles/5/release").param("allowIncomplete", "true"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INCOMPLETE_REVIEWS"))
                .andExpect(jsonPath("$.message").value(
                        "Cannot release this cycle: EMP001 has an incomplete L3 Review."
                ));

        verify(operations).release(5L);
    }
}
