package com.pms.performance_management_system.common.audit;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.pms.performance_management_system.common.exception_handling.GlobalExceptionHandler;
import com.pms.performance_management_system.common.configuration.TestClockConfiguration;
import com.pms.performance_management_system.kpi_management.dto.PageResponse;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(AuditHistoryController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({GlobalExceptionHandler.class, TestClockConfiguration.class})
class AuditHistoryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuditHistoryService service;

    @Test
    void shouldForwardAuditFiltersAndReturnPagedEntries() throws Exception {
        when(service.list("employee", "CYCLE", "RELEASE", LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 12, 31), 1, 10))
                .thenReturn(new PageResponse<>(List.of(), 1, 10, 0));

        mockMvc.perform(get("/api/v1/audit")
                        .param("q", "employee")
                        .param("entityType", "CYCLE")
                        .param("action", "RELEASE")
                        .param("from", "2026-01-01")
                        .param("to", "2026-12-31")
                        .param("page", "1")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.total").value(0));

        verify(service).list("employee", "CYCLE", "RELEASE", LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 12, 31), 1, 10);
    }

    @Test
    void shouldReturnBadRequestForInvalidDateParameter() throws Exception {
        mockMvc.perform(get("/api/v1/audit").param("from", "not-a-date"))
                .andExpect(status().isBadRequest());
    }
}
