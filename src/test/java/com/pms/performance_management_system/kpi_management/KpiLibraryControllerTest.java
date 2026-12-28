package com.pms.performance_management_system.kpi_management;

import com.pms.performance_management_system.common.exception_handling.ConflictException;
import com.pms.performance_management_system.common.exception_handling.GlobalExceptionHandler;
import com.pms.performance_management_system.common.exception_handling.ResourceNotFoundException;
import com.pms.performance_management_system.kpi_management.controller.KpiLibraryController;
import com.pms.performance_management_system.kpi_management.dto.ItemRequest;
import com.pms.performance_management_system.kpi_management.service.KpiLibraryService;

import java.time.Clock;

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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(KpiLibraryController.class)
@Import({
        KpiLibraryController.class,
        GlobalExceptionHandler.class,
        KpiLibraryControllerTest.TestSecurityConfig.class
})
class KpiLibraryControllerTest {

    private static final String CREATE_REQUEST = """
            {
              "name": "Technical Skills",
              "description": "Technical performance"
            }
            """;

    private static final String UPDATE_REQUEST = """
            {
              "name": "Updated Skills",
              "description": "Updated description",
              "version": 1
            }
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private KpiLibraryService kpiLibraryService;

    @TestConfiguration
    @EnableMethodSecurity
    static class TestSecurityConfig {

        @Bean
        SecurityFilterChain testSecurityFilterChain(HttpSecurity http)
                throws Exception {
            return http
                    .csrf(csrf -> csrf.disable())
                    .exceptionHandling(exceptions -> exceptions
                            .authenticationEntryPoint(
                                    new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                    .authorizeHttpRequests(auth ->
                            auth.anyRequest().authenticated())
                    .build();
        }

        @Bean
        Clock clock() {
            return Clock.systemUTC();
        }
    }

    // -------------------- Authentication and validation --------------------

    @Test
    void getDepartments_withoutAuthentication_returns401() throws Exception {
        mockMvc.perform(get("/api/v1/departments"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(authorities = "KPI_LIBRARY:VIEW")
    void getDepartments_withViewPermission_returns200() throws Exception {
        mockMvc.perform(get("/api/v1/departments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());

        verify(kpiLibraryService).departments();
    }

    @Test
    @WithMockUser(authorities = "KPI_LIBRARY:VIEW")
    void createCategory_withoutCreatePermission_returns403() throws Exception {
        mockMvc.perform(post("/api/v1/departments/1/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CREATE_REQUEST))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(authorities = "KPI_LIBRARY:CREATE")
    void createCategory_withBlankName_returns400() throws Exception {
        mockMvc.perform(post("/api/v1/departments/1/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "",
                                  "description": "Technical performance"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.name").exists());
    }

    @Test
    @WithMockUser(authorities = "KPI_LIBRARY:CREATE")
    void createKpi_withOversizedName_returns400() throws Exception {
        String request = """
                {
                  "name": "%s",
                  "description": "Test"
                }
                """.formatted("A".repeat(101));

        mockMvc.perform(post("/api/v1/categories/1/kpis")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.name").exists());
    }

    // -------------------- Create --------------------

    @Test
    @WithMockUser(authorities = "KPI_LIBRARY:CREATE")
    void createCategory_withPermission_returns201() throws Exception {
        mockMvc.perform(post("/api/v1/departments/1/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CREATE_REQUEST))
                .andExpect(status().isCreated());

        verify(kpiLibraryService).createCategory(eq(1L), any(ItemRequest.class));
    }

    @Test
    @WithMockUser(authorities = "KPI_LIBRARY:CREATE")
    void createKpi_withPermission_returns201() throws Exception {
        mockMvc.perform(post("/api/v1/categories/1/kpis")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CREATE_REQUEST))
                .andExpect(status().isCreated());

        verify(kpiLibraryService).createKpi(eq(1L), any(ItemRequest.class));
    }

    // -------------------- Update --------------------

    @Test
    @WithMockUser(authorities = "KPI_LIBRARY:EDIT")
    void updateCategory_withPermission_returns200() throws Exception {
        mockMvc.perform(put("/api/v1/categories/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(UPDATE_REQUEST))
                .andExpect(status().isOk());

        verify(kpiLibraryService).updateCategory(eq(1L), any(ItemRequest.class));
    }

    @Test
    @WithMockUser(authorities = "KPI_LIBRARY:EDIT")
    void updateKpi_withPermission_returns200() throws Exception {
        mockMvc.perform(put("/api/v1/kpis/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(UPDATE_REQUEST))
                .andExpect(status().isOk());

        verify(kpiLibraryService).updateKpi(eq(1L), any(ItemRequest.class));
    }

    // -------------------- Deactivate and reactivate --------------------

    @Test
    @WithMockUser(authorities = "KPI_LIBRARY:DELETE")
    void deactivateCategory_withPermission_returns204() throws Exception {
        mockMvc.perform(delete("/api/v1/categories/1"))
                .andExpect(status().isNoContent());

        verify(kpiLibraryService).setCategoryActive(1L, false);
    }

    @Test
    @WithMockUser(authorities = "KPI_LIBRARY:EDIT")
    void reactivateCategory_withPermission_returns204() throws Exception {
        mockMvc.perform(patch("/api/v1/categories/1/reactivate"))
                .andExpect(status().isNoContent());

        verify(kpiLibraryService).setCategoryActive(1L, true);
    }

    @Test
    @WithMockUser(authorities = "KPI_LIBRARY:DELETE")
    void deactivateKpi_withPermission_returns204() throws Exception {
        mockMvc.perform(delete("/api/v1/kpis/1"))
                .andExpect(status().isNoContent());

        verify(kpiLibraryService).setKpiActive(1L, false);
    }

    @Test
    @WithMockUser(authorities = "KPI_LIBRARY:EDIT")
    void reactivateKpi_withPermission_returns204() throws Exception {
        mockMvc.perform(patch("/api/v1/kpis/1/reactivate"))
                .andExpect(status().isNoContent());

        verify(kpiLibraryService).setKpiActive(1L, true);
    }

    // -------------------- Exception handling --------------------

    @Test
    @WithMockUser(authorities = "KPI_LIBRARY:CREATE")
    void createCategory_withMissingDepartment_returns404() throws Exception {
        when(kpiLibraryService.createCategory(eq(999L), any(ItemRequest.class)))
                .thenThrow(new ResourceNotFoundException("Department not found"));

        mockMvc.perform(post("/api/v1/departments/999/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CREATE_REQUEST))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Department not found"));
    }

    @Test
    @WithMockUser(authorities = "KPI_LIBRARY:CREATE")
    void createKpi_withDuplicateName_returns409() throws Exception {
        when(kpiLibraryService.createKpi(eq(1L), any(ItemRequest.class)))
                .thenThrow(new ConflictException("Duplicate KPI"));

        mockMvc.perform(post("/api/v1/categories/1/kpis")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CREATE_REQUEST))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("Duplicate KPI"));
    }

    @Test
    @WithMockUser(authorities = "KPI_LIBRARY:DELETE")
    void deactivateCategory_withMissingCategory_returns404() throws Exception {
        doThrow(new ResourceNotFoundException("Category not found"))
                .when(kpiLibraryService).setCategoryActive(999L, false);

        mockMvc.perform(delete("/api/v1/categories/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Category not found"));
    }
}