package com.pms.performance_management_system.access_control.service;

import com.pms.performance_management_system.access_control.dto.AccessControlDtos.ActiveRequest;
import com.pms.performance_management_system.access_control.dto.AccessControlDtos.EmployeeRoles;
import com.pms.performance_management_system.access_control.dto.AccessControlDtos.PermissionGrant;
import com.pms.performance_management_system.access_control.dto.AccessControlDtos.PermissionMappingsRequest;
import com.pms.performance_management_system.access_control.dto.AccessControlDtos.PermissionOption;
import com.pms.performance_management_system.access_control.dto.AccessControlDtos.ResourcePermission;
import com.pms.performance_management_system.access_control.dto.AccessControlDtos.ResourceRequest;
import com.pms.performance_management_system.access_control.dto.AccessControlDtos.ResourceSummary;
import com.pms.performance_management_system.access_control.dto.AccessControlDtos.RoleAssignmentOption;
import com.pms.performance_management_system.access_control.dto.AccessControlDtos.RoleCreateRequest;
import com.pms.performance_management_system.access_control.dto.AccessControlDtos.RolePermissionMatrix;
import com.pms.performance_management_system.access_control.dto.AccessControlDtos.RoleSummary;
import com.pms.performance_management_system.access_control.dto.AccessControlDtos.RoleUpdateRequest;
import com.pms.performance_management_system.access_control.repository.AccessControlRepository;
import com.pms.performance_management_system.common.Db.Row;
import com.pms.performance_management_system.common.audit.AuditLog;
import com.pms.performance_management_system.common.exception_handling.BusinessRuleException;
import com.pms.performance_management_system.common.exception_handling.ConflictException;
import com.pms.performance_management_system.common.exception_handling.ResourceNotFoundException;
import com.pms.performance_management_system.common.security.CurrentUser;
import com.pms.performance_management_system.kpi_management.dto.PageResponse;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(isolation = Isolation.READ_COMMITTED)
public class AccessControlService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final Set<String> SYSTEM_ROLE_CODES = Set.of("HR_ADMIN", "EMPLOYEE");
    private static final Set<String> SYSTEM_RESOURCE_CODES = Set.of("ACCESS_CONTROL", "USER_ADMIN", "EMPLOYEE");

    private final AccessControlRepository repository;
    private final CurrentUser currentUser;
    private final AuditLog audit;

    @Transactional(readOnly = true)
    public PageResponse<RoleSummary> roles(String query, int page, int size) {
        int safeSize = boundedSize(size);
        int safePage = Math.max(page, 0);
        String like = likePattern(query);
        long total = repository.countRoles(like);
        List<RoleSummary> items = repository.roles(like, safeSize, (long) safePage * safeSize)
                .stream().map(AccessControlService::roleSummary).toList();
        return new PageResponse<>(items, safePage, safeSize, total);
    }

    public RoleSummary createRole(RoleCreateRequest request) {
        String code = normalizeCode(request.roleCode(), 30);
        String name = requiredText(request.roleName(), "Role name");
        String description = optionalText(request.description());
        if (repository.countRoleCode(code, null) > 0) {
            throw new ConflictException("ROLE_CODE_EXISTS", "That role code is already in use");
        }
        if (repository.countRoleName(name, null) > 0) {
            throw new ConflictException("ROLE_NAME_EXISTS", "That role name is already in use");
        }
        long actor = currentUser.userId();
        long id;
        try {
            id = repository.insertRole(code, name, description, actor);
        } catch (DuplicateKeyException exception) {
            throw new ConflictException("ROLE_EXISTS", "A role with that code or name already exists");
        }
        audit.record("ROLE", id, "CREATE", actor, "roleCode=" + code);
        return role(id);
    }

    public RoleSummary updateRole(long id, RoleUpdateRequest request) {
        Row role = requireRole(id, true);
        String name = requiredText(request.roleName(), "Role name");
        String description = optionalText(request.description());
        if (repository.countRoleName(name, id) > 0) {
            throw new ConflictException("ROLE_NAME_EXISTS", "That role name is already in use");
        }
        if (!name.equals(role.str("role_name")) || !java.util.Objects.equals(description, role.str("description"))) {
            long actor = currentUser.userId();
            repository.updateRole(id, name, description, actor);
            audit.record("ROLE", id, "UPDATE", actor, "Role details updated");
        }
        return role(id);
    }

    public RoleSummary setRoleActive(long id, ActiveRequest request) {
        Row role = requireRole(id, true);
        boolean active = request.active();
        String code = role.str("role_code");
        if (!active && (role.bool("is_system_role") || SYSTEM_ROLE_CODES.contains(code))) {
            throw new BusinessRuleException("System roles cannot be deactivated");
        }
        if (role.bool("is_active") != active) {
            long actor = currentUser.userId();
            repository.setRoleActive(id, active, actor);
            audit.record("ROLE", id, active ? "ACTIVATE" : "DEACTIVATE", actor,
                    "roleCode=" + code);
        }
        return role(id);
    }

    @Transactional(readOnly = true)
    public PageResponse<ResourceSummary> resources(String query, int page, int size) {
        int safeSize = boundedSize(size);
        int safePage = Math.max(page, 0);
        String like = likePattern(query);
        long total = repository.countResources(like);
        List<ResourceSummary> items = repository.resources(like, safeSize, (long) safePage * safeSize)
                .stream().map(AccessControlService::resourceSummary).toList();
        return new PageResponse<>(items, safePage, safeSize, total);
    }

    public ResourceSummary createResource(ResourceRequest request) {
        String code = normalizeCode(request.resourceCode(), 50);
        String name = requiredText(request.resourceName(), "Resource name");
        String description = optionalText(request.description());
        String route = normalizeRoute(request.routePath());
        ensureResourceUnique(code, name, route, null);
        long actor = currentUser.userId();
        long id;
        try {
            id = repository.insertResource(code, name, description, route,
                    request.displayOrder(), request.showInMenu(), actor);
        } catch (DuplicateKeyException exception) {
            throw new ConflictException("RESOURCE_EXISTS", "A resource with that code, name, or route already exists");
        }
        audit.record("RESOURCE", id, "CREATE", actor, "resourceCode=" + code);
        return resource(id);
    }

    public ResourceSummary updateResource(long id, ResourceRequest request) {
        Row resource = requireResource(id, true);
        String name = requiredText(request.resourceName(), "Resource name");
        String description = optionalText(request.description());
        String route = normalizeRoute(request.routePath());
        ensureResourceUnique(resource.str("resource_code"), name, route, id);
        boolean changed = !name.equals(resource.str("resource_name"))
                || !java.util.Objects.equals(description, resource.str("description"))
                || !route.equals(resource.str("route_path"))
                || request.displayOrder() != resource.num("display_order")
                || request.showInMenu() != resource.bool("show_in_menu");
        if (changed) {
            long actor = currentUser.userId();
            repository.updateResource(id, name, description, route,
                    request.displayOrder(), request.showInMenu(), actor);
            audit.record("RESOURCE", id, "UPDATE", actor,
                    "resourceCode=" + resource.str("resource_code"));
        }
        return resource(id);
    }

    public ResourceSummary setResourceActive(long id, ActiveRequest request) {
        Row resource = requireResource(id, true);
        boolean active = request.active();
        String code = resource.str("resource_code");
        if (!active && (resource.bool("is_system_resource") || SYSTEM_RESOURCE_CODES.contains(code))) {
            throw new BusinessRuleException("System administration resources cannot be deactivated");
        }
        if (resource.bool("is_active") != active) {
            long actor = currentUser.userId();
            repository.setResourceActive(id, active, actor);
            audit.record("RESOURCE", id, active ? "ACTIVATE" : "DEACTIVATE", actor,
                    "resourceCode=" + code);
        }
        return resource(id);
    }

    @Transactional(readOnly = true)
    public RolePermissionMatrix rolePermissions(long roleId) {
        Row role = requireRole(roleId, false);
        return permissionMatrix(role, repository.permissionsForRole(roleId));
    }

    public RolePermissionMatrix updateRolePermissions(long roleId, PermissionMappingsRequest request) {
        Row role = requireRole(roleId, true);
        if (!role.bool("is_active")) {
            throw new BusinessRuleException("Permissions cannot be changed for an inactive role");
        }

        List<PermissionGrant> grants = request.mappings().stream()
                .sorted(Comparator.comparingLong(PermissionGrant::resourceId)
                        .thenComparingLong(PermissionGrant::permissionId))
                .toList();
        Set<MappingKey> desired = new LinkedHashSet<>();
        Map<MappingKey, String> desiredCodes = new java.util.LinkedHashMap<>();
        for (PermissionGrant grant : grants) {
            MappingKey key = new MappingKey(grant.resourceId(), grant.permissionId());
            if (!desired.add(key)) {
                throw new BusinessRuleException("Duplicate role-resource-permission mapping");
            }
        }
        for (PermissionGrant grant : grants) {
            MappingKey key = new MappingKey(grant.resourceId(), grant.permissionId());
            Row resource = requireResource(grant.resourceId(), true);
            if (!resource.bool("is_active")) {
                throw new BusinessRuleException("Permissions cannot be assigned to an inactive resource");
            }
            Row permission = repository.permission(grant.permissionId(), true)
                    .orElseThrow(() -> new ResourceNotFoundException("Permission not found"));
            if (!permission.bool("is_active")) {
                throw new BusinessRuleException("An inactive permission cannot be assigned");
            }
            desiredCodes.put(key, resource.str("resource_code") + ":" + permission.str("permission_code"));
        }
        Set<String> next = Set.copyOf(desiredCodes.values());
        enforceHrAdminAccess(role.str("role_code"), next);

        List<Row> currentRows = repository.activeRolePermissionCodes(roleId);
        Set<String> current = currentRows.stream().map(AccessControlService::mappingCode).collect(java.util.stream.Collectors.toSet());
        if (!current.equals(next)) {
            long actor = currentUser.userId();
            repository.deactivateRolePermissions(roleId, actor);
            for (MappingKey key : desired) {
                repository.activateRolePermission(roleId, key.resourceId(), key.permissionId(), actor);
            }
            Set<String> added = new java.util.TreeSet<>(next);
            added.removeAll(current);
            Set<String> removed = new java.util.TreeSet<>(current);
            removed.removeAll(next);
            audit.record("ROLE", roleId, "PERMISSIONS",
                    actor, "added=" + String.join(",", added) + "; removed=" + String.join(",", removed));
        }
        return permissionMatrix(requireRole(roleId, false), repository.permissionsForRole(roleId));
    }

    @Transactional(readOnly = true)
    public EmployeeRoles employeeRoles(long employeeId) {
        requireEmployee(employeeId, false);
        return employeeRolesResponse(repository.employeeRoles(employeeId));
    }

    public EmployeeRoles updateEmployeeRoles(long employeeId, List<String> roleCodes) {
        Row employee = requireEmployee(employeeId, true);
        if (!"ACTIVE".equals(employee.str("employment_status"))) {
            throw new BusinessRuleException("Roles can only be assigned to an active employee");
        }
        repository.lockHumanAccountForEmployee(employeeId);
        List<String> requested = normalizeRoleCodes(roleCodes);
        List<String> current = repository.assignedRoleCodesForEmployee(employeeId);
        List<Long> roleIds = new ArrayList<>();
        for (String code : requested) {
            Row role = repository.activeRoleByCode(code, true)
                    .orElseThrow(() -> new BusinessRuleException("Unknown or inactive role: " + code));
            roleIds.add(role.num("role_id"));
        }

        if (current.contains("HR_ADMIN") || requested.contains("HR_ADMIN")) {
            repository.lockHrAdminRole()
                    .orElseThrow(() -> new BusinessRuleException("The HR administrator role is unavailable"));
        }
        if (current.contains("HR_ADMIN") && !requested.contains("HR_ADMIN")
                && repository.hasEnabledHumanAccount(employeeId)
                && repository.countOtherEnabledHrAdmins(employeeId) == 0) {
            throw new BusinessRuleException("At least one enabled HR administrator must remain");
        }

        Set<String> before = Set.copyOf(current);
        Set<String> after = Set.copyOf(requested);
        if (!before.equals(after)) {
            long actor = currentUser.userId();
            repository.deactivateEmployeeRoles(employeeId, actor);
            for (long roleId : roleIds) {
                repository.activateEmployeeRole(employeeId, roleId, actor);
            }
            audit.record("EMPLOYEE", employeeId, "ROLES", actor,
                    "removed=" + difference(before, after) + "; added=" + difference(after, before));
        }
        return employeeRoles(employeeId);
    }

    private void enforceHrAdminAccess(String roleCode, Set<String> grants) {
        if (!"HR_ADMIN".equals(roleCode)) {
            return;
        }
        boolean canView = grants.contains("ACCESS_CONTROL:VIEW");
        boolean canEdit = grants.contains("ACCESS_CONTROL:EDIT");
        if (!canView || !canEdit) {
            throw new BusinessRuleException(
                    "HR_ADMIN must retain Access Control VIEW and EDIT permissions");
        }
    }

    private RolePermissionMatrix permissionMatrix(Row role, List<Row> rows) {
        List<ResourcePermission> resources = new ArrayList<>();
        long currentResource = -1;
        List<PermissionOption> permissions = new ArrayList<>();
        String resourceCode = null;
        String resourceName = null;
        String description = null;
        boolean resourceActive = false;
        for (Row row : rows) {
            long resourceId = row.num("resource_id");
            if (currentResource != -1 && resourceId != currentResource) {
                resources.add(new ResourcePermission(currentResource, resourceCode, resourceName,
                        description, resourceActive, List.copyOf(permissions)));
                permissions.clear();
            }
            currentResource = resourceId;
            resourceCode = row.str("resource_code");
            resourceName = row.str("resource_name");
            description = row.str("description");
            resourceActive = row.bool("resource_active");
            permissions.add(new PermissionOption(row.num("permission_id"), row.str("permission_code"),
                    row.str("permission_name"), row.bool("permission_active"), row.bool("granted")));
        }
        if (currentResource != -1) {
            resources.add(new ResourcePermission(currentResource, resourceCode, resourceName,
                    description, resourceActive, List.copyOf(permissions)));
        }
        return new RolePermissionMatrix(role.num("role_id"), role.str("role_code"), role.str("role_name"),
                role.bool("is_active"), role.bool("is_system_role"), List.copyOf(resources));
    }

    private EmployeeRoles employeeRolesResponse(List<Row> rows) {
        if (rows.isEmpty()) {
            throw new ResourceNotFoundException("Employee not found");
        }
        Row first = rows.get(0);
        List<RoleAssignmentOption> roles = rows.stream()
                .map(row -> new RoleAssignmentOption(row.num("role_id"), row.str("role_code"),
                        row.str("role_name"), row.bool("role_active"), row.bool("assigned")))
                .toList();
        return new EmployeeRoles(first.num("employee_id"), first.str("employee_code"),
                first.str("employee_name"), first.str("employment_status"), roles);
    }

    private void ensureResourceUnique(String code, String name, String route, Long exceptId) {
        if (repository.countResourceCode(code, exceptId) > 0) {
            throw new ConflictException("RESOURCE_CODE_EXISTS", "That resource code is already in use");
        }
        if (repository.countResourceName(name, exceptId) > 0) {
            throw new ConflictException("RESOURCE_NAME_EXISTS", "That resource name is already in use");
        }
        if (repository.countResourcePath(route, exceptId) > 0) {
            throw new ConflictException("RESOURCE_ROUTE_EXISTS", "That resource route is already in use");
        }
    }

    private RoleSummary role(long id) {
        Row row = requireRole(id, false);
        return roleSummary(row, repository.employeeCountForRole(id));
    }

    private ResourceSummary resource(long id) {
        return repository.resourceWithPermissions(id)
                .map(AccessControlService::resourceSummary)
                .orElseThrow(() -> new ResourceNotFoundException("Resource not found"));
    }

    private Row requireRole(long id, boolean lock) {
        return repository.role(id, lock).orElseThrow(() -> new ResourceNotFoundException("Role not found"));
    }

    private Row requireResource(long id, boolean lock) {
        return repository.resource(id, lock).orElseThrow(() -> new ResourceNotFoundException("Resource not found"));
    }

    private Row requireEmployee(long id, boolean lock) {
        return repository.employee(id, lock).orElseThrow(() -> new ResourceNotFoundException("Employee not found"));
    }

    private static RoleSummary roleSummary(Row row) {
        return roleSummary(row, row.num("employee_count"));
    }

    private static RoleSummary roleSummary(Row row, long employeeCount) {
        return new RoleSummary(row.num("role_id"), row.str("role_code"), row.str("role_name"),
                row.str("description"), row.bool("is_system_role"), row.bool("is_active"), employeeCount);
    }

    private static ResourceSummary resourceSummary(Row row) {
        String codes = row.str("permission_codes");
        List<String> permissions = codes == null || codes.isBlank() ? List.of() : List.of(codes.split(","));
        return new ResourceSummary(row.num("resource_id"), row.str("resource_code"), row.str("resource_name"),
                row.str("description"), row.str("route_path"), (int) row.num("display_order"),
                row.bool("show_in_menu"), row.bool("is_active"), row.bool("is_system_resource"), permissions);
    }

    private static String mappingCode(Row row) {
        return row.str("resource_code") + ":" + row.str("permission_code");
    }

    private static List<String> normalizeRoleCodes(List<String> codes) {
        if (codes == null || codes.isEmpty()) {
            throw new BusinessRuleException("At least one role must remain assigned");
        }
        LinkedHashSet<String> unique = new LinkedHashSet<>();
        for (String code : codes) {
            if (code == null || code.isBlank()) {
                throw new BusinessRuleException("Role codes must be non-empty");
            }
            String normalized = code.strip().toUpperCase(Locale.ROOT);
            if (!unique.add(normalized)) {
                throw new BusinessRuleException("Duplicate role assignments are not allowed");
            }
        }
        return unique.stream().sorted().toList();
    }

    private static String normalizeCode(String value, int maxLength) {
        String normalized = requiredText(value, "Code").toUpperCase(Locale.ROOT);
        if (normalized.length() > maxLength || !normalized.matches("[A-Z][A-Z0-9_]*")) {
            throw new BusinessRuleException("Code must start with a letter and contain only letters, numbers, or underscores");
        }
        return normalized;
    }

    private static String normalizeRoute(String value) {
        String route = requiredText(value, "Route");
        if (route.contains("//") || route.contains("..")) {
            throw new BusinessRuleException("Resource route is invalid");
        }
        return route;
    }

    private static String requiredText(String value, String field) {
        String normalized = value == null ? "" : value.strip();
        if (normalized.isEmpty()) {
            throw new BusinessRuleException(field + " is required");
        }
        return normalized;
    }

    private static String optionalText(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.strip();
    }

    private static String likePattern(String query) {
        String value = query == null ? "" : query.strip();
        return "%" + value.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
    }

    private static int boundedSize(int size) {
        return Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
    }

    private static String difference(Set<String> first, Set<String> second) {
        Set<String> values = new java.util.TreeSet<>(first);
        values.removeAll(second);
        return String.join(",", values);
    }

    private record MappingKey(long resourceId, long permissionId) {
    }
}
