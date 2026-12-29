package com.pms.performance_management_system.employee_management.controller;

import com.pms.performance_management_system.common.configuration.TimeConfig;
import com.pms.performance_management_system.common.exception_handling.ConflictException;
import com.pms.performance_management_system.common.exception_handling.GlobalExceptionHandler;
import com.pms.performance_management_system.common.exception_handling.ResourceNotFoundException;
import com.pms.performance_management_system.employee_management.dto.EmployeeRequest;
import com.pms.performance_management_system.employee_management.service.EmployeeService;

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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(EmployeeController.class)
@Import({
        GlobalExceptionHandler.class,
        EmployeeControllerTest.TestSecurityConfig.class,
        TimeConfig.class
})
class EmployeeControllerTest {

    private static final String BASE_URL = "/api/v1/employees";

    private static final String VALID_REQUEST = """
            {
              "employeeCode": "EMP-001",
              "firstName": "Test",
              "lastName": "Employee",
              "email": "employee@example.com",
              "phone": "9876543210",
              "departmentId": 10,
              "designationId": 20,
              "managerId": null,
              "techLeadId": null,
              "dateOfJoining": "2025-01-01",
              "employmentStatus": "ACTIVE"
            }
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private EmployeeService employeeService;

    @TestConfiguration
    @EnableMethodSecurity(prePostEnabled = true)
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
    }

    // Authentication and authorization

    @Test
    void getEmployee_withoutAuthentication_returns401() throws Exception {
        mockMvc.perform(get(BASE_URL + "/1"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(authorities = {"HR_ADMIN", "EMPLOYEE:CREATE"})
    void getEmployee_withoutViewPermission_returns403() throws Exception {
        mockMvc.perform(get(BASE_URL + "/1"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(authorities = "EMPLOYEE:VIEW")
    void getAnotherEmployee_withoutHrAdminRole_returns403() throws Exception {
        mockMvc.perform(get(BASE_URL + "/1"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(authorities = {"HR_ADMIN", "EMPLOYEE:VIEW"})
    void createEmployee_withoutCreatePermission_returns403() throws Exception {
        mockMvc.perform(post(BASE_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(authorities = {"HR_ADMIN", "EMPLOYEE:VIEW"})
    void updateEmployee_withoutUpdatePermission_returns403() throws Exception {
        mockMvc.perform(put(BASE_URL + "/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST))
                .andExpect(status().isForbidden());
    }

    // Create

    @Test
    @WithMockUser(authorities = {"HR_ADMIN", "EMPLOYEE:CREATE"})
    void createEmployee_withPermission_returns201() throws Exception {
        mockMvc.perform(post(BASE_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST))
                .andExpect(status().isCreated());

        verify(employeeService).create(any(EmployeeRequest.class));
    }

    @Test
    @WithMockUser(authorities = {"HR_ADMIN", "EMPLOYEE:CREATE"})
    void createEmployee_withBlankFirstName_returns400() throws Exception {

        String request = """
                {
                  "employeeCode": "EMP-001",
                  "firstName": "",
                  "lastName": "Employee",
                  "email": "employee@example.com",
                  "phone": "9876543210",
                  "departmentId": 10,
                  "designationId": 20,
                  "managerId": null,
                  "techLeadId": null,
                  "dateOfJoining": "2025-01-01",
                  "employmentStatus": "ACTIVE"
                }
                """;

        mockMvc.perform(post(BASE_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.firstName").exists());
    }

    @Test
    @WithMockUser(authorities = {"HR_ADMIN", "EMPLOYEE:CREATE"})
    void createEmployee_withInvalidEmail_returns400() throws Exception {

        String request = VALID_REQUEST.replace(
                "employee@example.com",
                "invalid-email"
        );

        mockMvc.perform(post(BASE_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.email").exists());
    }

    // Update

    @Test
    @WithMockUser(authorities = {"HR_ADMIN", "EMPLOYEE:EDIT"})
    void updateEmployee_withPermission_returns200() throws Exception {

        mockMvc.perform(put(BASE_URL + "/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST))
                .andExpect(status().isOk());

        verify(employeeService).update(
                eq(1L),
                any(EmployeeRequest.class)
        );
    }

    @Test
    @WithMockUser(authorities = {"HR_ADMIN", "EMPLOYEE:EDIT"})
    void updateEmployee_withInvalidPhone_returns400() throws Exception {

        String request = VALID_REQUEST.replace(
                "9876543210",
                "ABC123"
        );

        mockMvc.perform(put(BASE_URL + "/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.phone").exists());
    }

    // Get employee

    @Test
    @WithMockUser(authorities = {"HR_ADMIN", "EMPLOYEE:VIEW"})
    void getEmployee_withViewPermission_returns200() throws Exception {

        mockMvc.perform(get(BASE_URL + "/1"))
                .andExpect(status().isOk());

        verify(employeeService).get(1L);
    }

    // List employees

    @Test
    @WithMockUser(authorities = {"HR_ADMIN", "EMPLOYEE:VIEW"})
    void listEmployees_withDefaultPagination_returns200() throws Exception {

        mockMvc.perform(get(BASE_URL))
                .andExpect(status().isOk());

        verify(employeeService).list(null, null, null, null, 0, 20);
    }

    @Test
    @WithMockUser(authorities = {"HR_ADMIN", "EMPLOYEE:VIEW"})
    void listEmployees_withSearchAndPagination_returns200() throws Exception {

        mockMvc.perform(get(BASE_URL)
                        .param("query", "Test")
                        .param("page", "1")
                        .param("size", "10"))
                .andExpect(status().isOk());

        verify(employeeService).list("Test", null, null, null, 1, 10);
    }

    // Exception handling

    @Test
    @WithMockUser(authorities = {"HR_ADMIN", "EMPLOYEE:CREATE"})
    void createEmployee_withDuplicateCode_returns409() throws Exception {

        when(employeeService.create(any(EmployeeRequest.class)))
                .thenThrow(new ConflictException(
                        "Employee code already exists."
                ));

        mockMvc.perform(post(BASE_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message")
                        .value("Employee code already exists."));
    }

    @Test
    @WithMockUser(authorities = {"HR_ADMIN", "EMPLOYEE:VIEW"})
    void getEmployee_whenNotFound_returns404() throws Exception {

        when(employeeService.get(999L))
                .thenThrow(new ResourceNotFoundException(
                        "Employee not found."
                ));

        mockMvc.perform(get(BASE_URL + "/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message")
                        .value("Employee not found."));
    }

    @Test
    @WithMockUser(authorities = {"HR_ADMIN", "EMPLOYEE:EDIT"})
    void updateEmployee_whenNotFound_returns404() throws Exception {

        when(employeeService.update(
                eq(999L),
                any(EmployeeRequest.class)
        )).thenThrow(new ResourceNotFoundException(
                "Employee not found."
        ));

        mockMvc.perform(put(BASE_URL + "/999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }
}
