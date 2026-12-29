package com.pms.performance_management_system.appraisal.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.pms.performance_management_system.appraisal.domain.Stage;
import com.pms.performance_management_system.appraisal.service.AppraisalService;
import com.pms.performance_management_system.appraisal.service.KpiRequestService;
import com.pms.performance_management_system.common.exception_handling.GlobalExceptionHandler;
import com.pms.performance_management_system.common.configuration.TestClockConfiguration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(AppraisalController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({GlobalExceptionHandler.class, TestClockConfiguration.class})
class AppraisalControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AppraisalService appraisals;

    @MockitoBean
    private KpiRequestService kpiRequests;

    @Test
    void shouldSubmitOwnAppraisalAndReturnUpdatedView() throws Exception {
        when(appraisals.saveMine(eq(12L), any(AppraisalService.ReviewRequest.class), eq(true)))
                .thenReturn(new AppraisalService.View(
                        12L, "Annual", "E012", "Taylor Employee", "SELF_SUBMITTED", null,
                        Map.of(), List.of(), List.of(), Stage.SELF, false, false, false, null));

        mockMvc.perform(post("/api/v1/my/appraisals/12/submit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comments\":\"Completed objectives\",\"ratings\":[]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(12))
                .andExpect(jsonPath("$.progress").value("SELF_SUBMITTED"));

        verify(appraisals).saveMine(eq(12L), any(AppraisalService.ReviewRequest.class), eq(true));
    }

    @Test
    void shouldRejectRatingWithoutKpiIdBeforeCallingService() throws Exception {
        mockMvc.perform(post("/api/v1/my/appraisals/12/submit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ratings\":[{\"rating\":4}]}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(appraisals);
    }

    @Test
    void shouldCreateKpiRequestWithCreatedStatus() throws Exception {
        mockMvc.perform(post("/api/v1/my/appraisals/12/kpi-requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"kpiId\":91,\"reason\":\"Additional assignment\"}"))
                .andExpect(status().isCreated());

        verify(kpiRequests).create(12L, 91L, "Additional assignment");
    }

    @Test
    void shouldMarkGoalSettingComplete() throws Exception {
        mockMvc.perform(post("/api/v1/my/appraisals/12/goals-complete"))
                .andExpect(status().isNoContent());

        verify(appraisals).markGoalsComplete(12L);
    }
}
