
        package com.pms.performance_management_system.employee_management.dto;

import com.pms.performance_management_system.employee_management.entity.EmploymentStatus;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record EmployeeRequest(

        @NotBlank
        @Size(max = 30)
        String employeeCode,

        @NotBlank
        @Size(max = 100)
        String firstName,

        @NotBlank
        @Size(max = 100)
        String lastName,

        @NotBlank
        @Email
        @Size(max = 255)
        String email,

        @Pattern(regexp = "^[0-9+() -]{7,20}$")
        String phone,

        @NotNull
        Long departmentId,

        @NotNull
        Long designationId,

        Long managerId,

        Long techLeadId,

        @NotNull
        LocalDate dateOfJoining,

        @NotNull
        EmploymentStatus employmentStatus
) {
}
