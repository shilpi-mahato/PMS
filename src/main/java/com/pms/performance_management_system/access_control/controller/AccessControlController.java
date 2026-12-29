package com.pms.performance_management_system.access_control.controller;

import com.pms.performance_management_system.access_control.dto.AccessControlDtos.ActiveRequest;
import com.pms.performance_management_system.access_control.dto.AccessControlDtos.EmployeeRoles;
import com.pms.performance_management_system.access_control.dto.AccessControlDtos.EmployeeRolesRequest;
import com.pms.performance_management_system.access_control.dto.AccessControlDtos.PermissionMappingsRequest;
import com.pms.performance_management_system.access_control.dto.AccessControlDtos.ResourceRequest;
import com.pms.performance_management_system.access_control.dto.AccessControlDtos.ResourceSummary;
import com.pms.performance_management_system.access_control.dto.AccessControlDtos.RoleCreateRequest;
import com.pms.performance_management_system.access_control.dto.AccessControlDtos.RolePermissionMatrix;
import com.pms.performance_management_system.access_control.dto.AccessControlDtos.RoleSummary;
import com.pms.performance_management_system.access_control.dto.AccessControlDtos.RoleUpdateRequest;
import com.pms.performance_management_system.access_control.service.AccessControlService;
import com.pms.performance_management_system.kpi_management.dto.PageResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/access-control")
@RequiredArgsConstructor
public class AccessControlController {

    private static final String VIEW = "hasAuthority('HR_ADMIN') and hasAuthority('ACCESS_CONTROL:VIEW')";
    private static final String CREATE = "hasAuthority('HR_ADMIN') and hasAuthority('ACCESS_CONTROL:CREATE')";
    private static final String EDIT = "hasAuthority('HR_ADMIN') and hasAuthority('ACCESS_CONTROL:EDIT')";

    private final AccessControlService accessControl;

    @GetMapping("/roles")
    @PreAuthorize(VIEW)
    public PageResponse<RoleSummary> roles(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return accessControl.roles(q, page, size);
    }

    @PostMapping("/roles")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(CREATE)
    public RoleSummary createRole(@Valid @RequestBody RoleCreateRequest request) {
        return accessControl.createRole(request);
    }

    @PutMapping("/roles/{id}")
    @PreAuthorize(EDIT)
    public RoleSummary updateRole(@PathVariable long id, @Valid @RequestBody RoleUpdateRequest request) {
        return accessControl.updateRole(id, request);
    }

    @PutMapping("/roles/{id}/active")
    @PreAuthorize(EDIT)
    public RoleSummary setRoleActive(@PathVariable long id, @Valid @RequestBody ActiveRequest request) {
        return accessControl.setRoleActive(id, request);
    }

    @GetMapping("/resources")
    @PreAuthorize(VIEW)
    public PageResponse<ResourceSummary> resources(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size
    ) {
        return accessControl.resources(q, page, size);
    }

    @PostMapping("/resources")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(CREATE)
    public ResourceSummary createResource(@Valid @RequestBody ResourceRequest request) {
        return accessControl.createResource(request);
    }

    @PutMapping("/resources/{id}")
    @PreAuthorize(EDIT)
    public ResourceSummary updateResource(@PathVariable long id, @Valid @RequestBody ResourceRequest request) {
        return accessControl.updateResource(id, request);
    }

    @PutMapping("/resources/{id}/active")
    @PreAuthorize(EDIT)
    public ResourceSummary setResourceActive(@PathVariable long id, @Valid @RequestBody ActiveRequest request) {
        return accessControl.setResourceActive(id, request);
    }

    @GetMapping("/roles/{roleId}/permissions")
    @PreAuthorize(VIEW)
    public RolePermissionMatrix rolePermissions(@PathVariable long roleId) {
        return accessControl.rolePermissions(roleId);
    }

    @PutMapping("/roles/{roleId}/permissions")
    @PreAuthorize(EDIT)
    public RolePermissionMatrix updateRolePermissions(
            @PathVariable long roleId,
            @Valid @RequestBody PermissionMappingsRequest request
    ) {
        return accessControl.updateRolePermissions(roleId, request);
    }

    @GetMapping("/employees/{employeeId}/roles")
    @PreAuthorize(VIEW)
    public EmployeeRoles employeeRoles(@PathVariable long employeeId) {
        return accessControl.employeeRoles(employeeId);
    }

    @PutMapping("/employees/{employeeId}/roles")
    @PreAuthorize(EDIT)
    public EmployeeRoles updateEmployeeRoles(
            @PathVariable long employeeId,
            @Valid @RequestBody EmployeeRolesRequest request
    ) {
        return accessControl.updateEmployeeRoles(employeeId, request.roleCodes());
    }
}
