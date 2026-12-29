
package com.pms.performance_management_system.employee_management.controller;

import com.pms.performance_management_system.employee_management.dto.EmployeeRequest;
import com.pms.performance_management_system.employee_management.dto.EmployeeResponse;
import com.pms.performance_management_system.employee_management.entity.EmploymentStatus;
import com.pms.performance_management_system.employee_management.service.EmployeeService;
import com.pms.performance_management_system.kpi_management.dto.PageResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;
@RestController
@RequestMapping("/api/v1/employees")
@RequiredArgsConstructor
public class EmployeeController {

    private final EmployeeService employeeService;

    /**
     * Creates a new employee.
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('HR_ADMIN') and hasAuthority('EMPLOYEE:CREATE')")
    public EmployeeResponse create(
            @Valid @RequestBody EmployeeRequest request
    ) {
        return employeeService.create(request);
    }

    /**
     * Updates an existing employee.
     */
    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('HR_ADMIN') and hasAuthority('EMPLOYEE:EDIT')")
    public EmployeeResponse update(
            @PathVariable Long id,
            @Valid @RequestBody EmployeeRequest request
    ) {
        return employeeService.update(id, request);
    }

    /**
     * Retrieves an employee by ID.
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('HR_ADMIN') and hasAuthority('EMPLOYEE:VIEW')")
    public EmployeeResponse get(
            @PathVariable Long id
    ) {
        return employeeService.get(id);
    }

    /**
     * Retrieves employees with pagination and optional name search.
     */
    @GetMapping
    @PreAuthorize("hasAuthority('HR_ADMIN') and hasAuthority('EMPLOYEE:VIEW')")
    public PageResponse<EmployeeResponse> list(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) EmploymentStatus status,
            @RequestParam(required = false) Long departmentId,
            @RequestParam(required = false) Long designationId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return employeeService.list(query, status, departmentId, designationId, page, size);
    }
}
