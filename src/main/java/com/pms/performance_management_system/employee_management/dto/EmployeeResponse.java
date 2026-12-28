

        package com.pms.performance_management_system.employee_management.dto;

import com.pms.performance_management_system.employee_management.entity.Employee;
import com.pms.performance_management_system.employee_management.entity.EmploymentStatus;
import java.time.LocalDate;

public record EmployeeResponse(
        Long id,
        String employeeCode,
        String firstName,
        String lastName,
        String fullName,
        String email,
        String phone,
        Long departmentId,
        String departmentName,
        Long designationId,
        String designationCode,
        String designationName,
        Long managerId,
        String managerName,
        Long techLeadId,
        String techLeadName,
        LocalDate dateOfJoining,
        EmploymentStatus employmentStatus
) {

    public static EmployeeResponse from(Employee employee) {
        return new EmployeeResponse(
                employee.getId(),
                employee.getEmployeeCode(),
                employee.getFirstName(),
                employee.getLastName(),
                employee.getFirstName() + " " + employee.getLastName(),
                employee.getEmail(),
                employee.getPhone(),
                employee.getDepartment().getId(),
                employee.getDepartment().getName(),
                employee.getDesignation().getId(),
                employee.getDesignation().getCode(),
                employee.getDesignation().getName(),
                employee.getManager() != null
                        ? employee.getManager().getId()
                        : null,
                employee.getManager() != null
                        ? employee.getManager().getFirstName()
                        + " " + employee.getManager().getLastName()
                        : null,
                employee.getTechLead() != null
                        ? employee.getTechLead().getId()
                        : null,
                employee.getTechLead() != null
                        ? employee.getTechLead().getFirstName()
                        + " " + employee.getTechLead().getLastName()
                        : null,
                employee.getDateOfJoining(),
                employee.getEmploymentStatus()
        );
    }
}

