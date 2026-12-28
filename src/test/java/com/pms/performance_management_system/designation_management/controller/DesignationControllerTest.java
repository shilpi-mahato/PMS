package com.pms.performance_management_system.designation_management.controller;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.pms.performance_management_system.designation_management.dto.DesignationOption;
import com.pms.performance_management_system.designation_management.service.DesignationService;
import com.pms.performance_management_system.common.configuration.TestClockConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(DesignationController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(TestClockConfiguration.class)
class DesignationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DesignationService designationService;

    @Test
    void shouldReturnDesignationsForDepartment() throws Exception {
        when(designationService.listActive(4L))
                .thenReturn(java.util.List.of(new DesignationOption(11L, "Senior Analyst")));

        mockMvc.perform(get("/api/v1/designations").param("departmentId", "4"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(11))
                .andExpect(jsonPath("$[0].name").value("Senior Analyst"));

        verify(designationService).listActive(4L);
    }

    @Test
    void shouldRejectMissingDepartmentId() throws Exception {
        mockMvc.perform(get("/api/v1/designations"))
                .andExpect(status().isBadRequest());
    }
}
