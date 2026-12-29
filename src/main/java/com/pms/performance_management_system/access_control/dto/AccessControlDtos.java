package com.pms.performance_management_system.access_control.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

public final class AccessControlDtos {

    private AccessControlDtos() {
    }

    public record RoleCreateRequest(
            @NotBlank
            @Size(max = 30)
            @Pattern(regexp = "[A-Za-z][A-Za-z0-9_]{1,29}")
            String roleCode,
            @NotBlank @Size(max = 100) String roleName,
            @Size(max = 500) String description
    ) {
    }

    public record RoleUpdateRequest(
            @NotBlank @Size(max = 100) String roleName,
            @Size(max = 500) String description
    ) {
    }

    public record ResourceRequest(
            @NotBlank
            @Size(max = 50)
            @Pattern(regexp = "[A-Za-z][A-Za-z0-9_]{1,49}")
            String resourceCode,
            @NotBlank @Size(max = 100) String resourceName,
            @Size(max = 500) String description,
            @NotBlank
            @Size(max = 200)
            @Pattern(regexp = "/[A-Za-z0-9][A-Za-z0-9_/-]*")
            String routePath,
            @NotNull @Min(0) Integer displayOrder,
            @NotNull Boolean showInMenu
    ) {
    }

    public record ActiveRequest(@NotNull Boolean active) {
    }

    public record RoleSummary(
            long id,
            String code,
            String name,
            String description,
            boolean systemRole,
            boolean active,
            long employeeCount
    ) {
    }

    public record ResourceSummary(
            long id,
            String code,
            String name,
            String description,
            String routePath,
            int displayOrder,
            boolean showInMenu,
            boolean active,
            boolean systemResource,
            List<String> permissions
    ) {
    }

    public record PermissionGrant(
            @NotNull Long resourceId,
            @NotNull Long permissionId
    ) {
    }

    public record PermissionMappingsRequest(
            @NotNull @Size(max = 1000) List<@Valid PermissionGrant> mappings
    ) {
    }

    public record PermissionOption(
            long id,
            String code,
            String name,
            boolean active,
            boolean granted
    ) {
    }

    public record ResourcePermission(
            long resourceId,
            String resourceCode,
            String resourceName,
            String description,
            boolean active,
            List<PermissionOption> permissions
    ) {
    }

    public record RolePermissionMatrix(
            long roleId,
            String roleCode,
            String roleName,
            boolean roleActive,
            boolean systemRole,
            List<ResourcePermission> resources
    ) {
    }

    public record RoleAssignmentOption(
            long id,
            String code,
            String name,
            boolean active,
            boolean assigned
    ) {
    }

    public record EmployeeRoles(
            long employeeId,
            String employeeCode,
            String employeeName,
            String employmentStatus,
            List<RoleAssignmentOption> roles
    ) {
    }

    public record EmployeeRolesRequest(
            @NotEmpty @Size(max = 100) List<@NotBlank @Size(max = 30) String> roleCodes
    ) {
    }
}
