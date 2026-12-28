package com.pms.performance_management_system.appraisal.controller;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.pms.performance_management_system.appraisal.service.AppraisalService;
import com.pms.performance_management_system.appraisal.service.ReportService;
import com.pms.performance_management_system.common.configuration.TestClockConfiguration;
import com.pms.performance_management_system.common.exception_handling.GlobalExceptionHandler;
import com.pms.performance_management_system.kpi_management.dto.PageResponse;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ReportController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({GlobalExceptionHandler.class, TestClockConfiguration.class})
class ReportControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ReportService reports;

    @MockitoBean
    private AppraisalService appraisals;

    @Test
    void shouldReturnPagedScoresUsingRequestedFilters() throws Exception {
        ReportService.Score score = new ReportService.Score(
                17L, "E017", "Taylor Employee", "Operations", "Analyst", "L3_SUBMITTED",
                null, null, null, null, null);
        when(reports.scores(5L, 2L, 3L, "E", 10, 10)).thenReturn(List.of(score));
        when(reports.scoreCount(5L, 2L, 3L, "E")).thenReturn(1L);

        mockMvc.perform(get("/api/v1/reports/scores")
                        .param("cycleId", "5")
                        .param("departmentId", "2")
                        .param("designationId", "3")
                        .param("q", "E")
                        .param("page", "1")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].employeeCode").value("E017"));

        verify(reports).scores(5L, 2L, 3L, "E", 10, 10);
        verify(reports).scoreCount(5L, 2L, 3L, "E");
    }

    @Test
    void shouldReturnRatingDistribution() throws Exception {
        when(reports.distribution(5L, null, null, "")).thenReturn(Map.of(4, 3L));

        mockMvc.perform(get("/api/v1/reports/distribution").param("cycleId", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$['4']").value(3));
    }
}
