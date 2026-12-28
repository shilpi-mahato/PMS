package com.pms.performance_management_system.performance_cycle_management.controller;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.pms.performance_management_system.common.exception_handling.GlobalExceptionHandler;
import com.pms.performance_management_system.common.configuration.TestClockConfiguration;
import com.pms.performance_management_system.kpi_management.dto.PageResponse;
import com.pms.performance_management_system.performance_cycle_management.entity.CycleStatus;
import com.pms.performance_management_system.performance_cycle_management.service.PerformanceCycleService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(PerformanceCycleController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({GlobalExceptionHandler.class, TestClockConfiguration.class})
class PerformanceCycleControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PerformanceCycleService service;

    @Test
    void shouldForwardCycleSearchAndStatusFilters() throws Exception {
        when(service.list("annual", CycleStatus.LAUNCHED, 1, 5))
                .thenReturn(new PageResponse<>(List.of(), 1, 5, 0));

        mockMvc.perform(get("/api/v1/cycles")
                        .param("q", "annual")
                        .param("status", "LAUNCHED")
                        .param("page", "1")
                        .param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(5));

        verify(service).list("annual", CycleStatus.LAUNCHED, 1, 5);
    }

    @Test
    void shouldRejectUnknownCycleStatus() throws Exception {
        mockMvc.perform(get("/api/v1/cycles").param("status", "NOT_A_STATUS"))
                .andExpect(status().isBadRequest());
    }
}
