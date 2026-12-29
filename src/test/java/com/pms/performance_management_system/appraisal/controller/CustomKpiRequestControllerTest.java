package com.pms.performance_management_system.appraisal.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.pms.performance_management_system.appraisal.service.KpiRequestService;
import com.pms.performance_management_system.common.configuration.TimeConfig;
import com.pms.performance_management_system.common.exception_handling.GlobalExceptionHandler;
import com.pms.performance_management_system.common.security.CurrentUser;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(CustomKpiRequestController.class)
@Import({
        GlobalExceptionHandler.class,
        CustomKpiRequestControllerTest.TestSecurityConfig.class,
        TimeConfig.class
})
class CustomKpiRequestControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private KpiRequestService requests;

    @MockitoBean(name = "currentUser")
    private CurrentUser currentUser;

    @BeforeEach
    void setUp() {
        when(currentUser.isDirector()).thenReturn(false);
    }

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
    @WithMockUser(authorities = {"MY_APPRAISAL:CREATE"})
    void employeeCanSubmitValidatedCustomRequest() throws Exception {
        when(requests.submitCustom(eq(21L), any(KpiRequestService.CustomSubmission.class))).thenReturn(55L);

        mockMvc.perform(post("/api/v1/my/appraisals/21/custom-kpi-requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "proposedName": "On-Time Delivery",
                                  "description": "Deliver committed work on schedule.",
                                  "suggestedCategory": "Delivery",
                                  "measurementCriteria": "At least 95 percent on time.",
                                  "justification": "This is not in the current KPI list."
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(55));

        verify(requests).submitCustom(eq(21L), any(KpiRequestService.CustomSubmission.class));
    }

    @Test
    @WithMockUser(authorities = {"MY_APPRAISAL:CREATE"})
    void rejectsBlankProposalFieldsBeforeServiceCall() throws Exception {
        mockMvc.perform(post("/api/v1/my/appraisals/21/custom-kpi-requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "proposedName": " ",
                                  "description": "Description",
                                  "suggestedCategory": "Delivery",
                                  "measurementCriteria": "Measure it",
                                  "justification": "Reason"
                                }
                                """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(requests);
    }

    @Test
    @WithMockUser(authorities = {"EMPLOYEE", "MY_REVIEWS:APPROVE"})
    void nonHrReviewerCannotViewOrDecideCustomRequests() throws Exception {
        mockMvc.perform(get("/api/v1/kpi-requests/custom"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/kpi-requests/custom/55/decision")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"approve": false, "comment": "Not approved"}
                                """))
                .andExpect(status().isForbidden());

        verifyNoInteractions(requests);
    }

    @Test
    @WithMockUser(authorities = {"HR_ADMIN", "KPI_REQUESTS:VIEW"})
    void hrCanViewTheDedicatedQueue() throws Exception {
        when(requests.pendingCustomRequests()).thenReturn(List.of());

        mockMvc.perform(get("/api/v1/kpi-requests/custom"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());

        verify(requests).pendingCustomRequests();
    }

    @Test
    @WithMockUser(authorities = {"HR_ADMIN", "KPI_REQUESTS:APPROVE"})
    void hrCanDecideRequestWithCommentAndCategory() throws Exception {
        mockMvc.perform(post("/api/v1/kpi-requests/custom/55/decision")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"approve": true, "categoryId": 4, "comment": "Approved for this cycle"}
                                """))
                .andExpect(status().isNoContent());

        verify(requests).decideCustom(55L, true, 4L, "Approved for this cycle");
    }

    @Test
    @WithMockUser(authorities = {"HR_ADMIN", "KPI_REQUESTS:APPROVE"})
    void requiresCommentForDecision() throws Exception {
        mockMvc.perform(post("/api/v1/kpi-requests/custom/55/decision")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"approve": false, "comment": " "}
                                """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(requests);
    }
}
