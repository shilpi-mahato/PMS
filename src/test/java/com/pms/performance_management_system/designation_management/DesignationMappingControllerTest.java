package com.pms.performance_management_system.designation_management;

import com.pms.performance_management_system.common.exception_handling.GlobalExceptionHandler;
import com.pms.performance_management_system.designation_management.controller.DesignationMappingController;
import com.pms.performance_management_system.designation_management.dto.DesignationMappingRequest;
import com.pms.performance_management_system.designation_management.dto.DesignationMappingResponse;
import com.pms.performance_management_system.designation_management.service.DesignationMappingService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(DesignationMappingController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({
        GlobalExceptionHandler.class,
        DesignationMappingControllerTest.ClockTestConfig.class
})
class DesignationMappingControllerTest {

    private static final String URL =
            "/api/v1/designations/{designationId}/kpi-mapping";

    private static final String VALID_BODY = """
            {
              "categories": [
                {
                  "categoryId": 1,
                  "weightage": 100.00,
                  "kpis": [
                    {
                      "kpiId": 1,
                      "targetDescription": "Complete assigned goals"
                    }
                  ]
                }
              ]
            }
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DesignationMappingService designationMappingService;

    @TestConfiguration
    static class ClockTestConfig {

        @Bean
        Clock clock() {
            return Clock.fixed(
                    Instant.parse("2026-12-24T00:00:00Z"),
                    ZoneOffset.UTC
            );
        }
    }

    @Test
    void getMapping_shouldReturnBadRequest_whenIdIsZero()
            throws Exception {

        mockMvc.perform(get(URL, 0))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.fieldErrors.designationId").exists());

        verifyNoInteractions(designationMappingService);
    }

    @Test
    void updateMapping_shouldReturnBadRequest_whenIdIsNegative()
            throws Exception {

        mockMvc.perform(put(URL, -1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.fieldErrors.designationId").exists());

        verifyNoInteractions(designationMappingService);
    }

    @Test
    void getMapping_shouldReturnMapping_whenDesignationIdIsValid()
            throws Exception {

        when(designationMappingService.getMapping(1L))
                .thenReturn(mappingResponse());

        mockMvc.perform(get(URL, 1L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.designationId").value(1))
                .andExpect(jsonPath("$.departmentId").value(2))
                .andExpect(jsonPath("$.categories.length()").value(1))
                .andExpect(jsonPath("$.categories[0].categoryId").value(1))
                .andExpect(jsonPath("$.categories[0].weightage").value(100.0))
                .andExpect(jsonPath("$.categories[0].kpis.length()").value(1))
                .andExpect(jsonPath("$.categories[0].kpis[0].kpiId").value(1))
                .andExpect(jsonPath(
                        "$.categories[0].kpis[0].targetDescription")
                        .value("Complete assigned goals"));

        verify(designationMappingService).getMapping(1L);
    }

    @Test
    void replaceMapping_shouldReturnMapping_whenRequestIsValid()
            throws Exception {

        when(designationMappingService.replaceMapping(
                eq(1L),
                org.mockito.ArgumentMatchers.any(DesignationMappingRequest.class)))
                .thenReturn(mappingResponse());

        mockMvc.perform(put(URL, 1L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.designationId").value(1))
                .andExpect(jsonPath("$.departmentId").value(2))
                .andExpect(jsonPath("$.categories.length()").value(1))
                .andExpect(jsonPath("$.categories[0].categoryId").value(1))
                .andExpect(jsonPath("$.categories[0].weightage").value(100.0))
                .andExpect(jsonPath("$.categories[0].kpis.length()").value(1))
                .andExpect(jsonPath("$.categories[0].kpis[0].kpiId").value(1))
                .andExpect(jsonPath(
                        "$.categories[0].kpis[0].targetDescription")
                        .value("Complete assigned goals"));

        ArgumentCaptor<DesignationMappingRequest> captor =
                ArgumentCaptor.forClass(DesignationMappingRequest.class);

        verify(designationMappingService)
                .replaceMapping(eq(1L), captor.capture());

        DesignationMappingRequest request = captor.getValue();

        assertEquals(1, request.categories().size());

        var category = request.categories().get(0);
        assertEquals(Long.valueOf(1L), category.categoryId());
        assertEquals(0, new BigDecimal("100.00")
                .compareTo(category.weightage()));
        assertEquals(1, category.kpis().size());

        var kpi = category.kpis().get(0);
        assertEquals(Long.valueOf(1L), kpi.kpiId());
        assertEquals("Complete assigned goals", kpi.targetDescription());
    }

    @Test
    void replaceMapping_shouldReturnBadRequest_whenCategoriesAreEmpty()
            throws Exception {

        assertInvalidBody("""
                {
                  "categories": []
                }
                """);
    }

    @Test
    void replaceMapping_shouldReturnBadRequest_whenCategoryIdIsMissing()
            throws Exception {

        assertInvalidBody("""
                {
                  "categories": [
                    {
                      "weightage": 100.00,
                      "kpis": [
                        {
                          "kpiId": 1,
                          "targetDescription": "Complete assigned goals"
                        }
                      ]
                    }
                  ]
                }
                """);
    }

    @Test
    void replaceMapping_shouldReturnBadRequest_whenWeightageExceedsMaximum()
            throws Exception {

        assertInvalidBody("""
                {
                  "categories": [
                    {
                      "categoryId": 1,
                      "weightage": 100.01,
                      "kpis": [
                        {
                          "kpiId": 1,
                          "targetDescription": "Complete assigned goals"
                        }
                      ]
                    }
                  ]
                }
                """);
    }

    @Test
    void replaceMapping_shouldReturnBadRequest_whenKpisAreEmpty()
            throws Exception {

        assertInvalidBody("""
                {
                  "categories": [
                    {
                      "categoryId": 1,
                      "weightage": 100.00,
                      "kpis": []
                    }
                  ]
                }
                """);
    }

    private void assertInvalidBody(String body) throws Exception {
        mockMvc.perform(put(URL, 1L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        verifyNoInteractions(designationMappingService);
    }

    private DesignationMappingResponse mappingResponse() {
        return new DesignationMappingResponse(
                1L,
                2L,
                List.of(new DesignationMappingResponse.CategoryMapping(
                        1L,
                        new BigDecimal("100.00"),
                        List.of(new DesignationMappingResponse.KpiMapping(
                                1L,
                                "Complete assigned goals"
                        ))
                ))
        );
    }
    @Test
    void replaceMapping_shouldReturnBadRequest_whenKpiIdIsNegative()
            throws Exception {

        String body = """
            {
              "categories": [
                {
                  "categoryId": 1,
                  "weightage": 100.00,
                  "kpis": [
                    {
                      "kpiId": -1,
                      "targetDescription": "Complete assigned goals"
                    }
                  ]
                }
              ]
            }
            """;

        assertInvalidBody(body);
    }
}