package com.pms.performance_management_system.access_control;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pms.performance_management_system.access_control.dto.AccessControlDtos.ActiveRequest;
import com.pms.performance_management_system.access_control.dto.AccessControlDtos.PermissionGrant;
import com.pms.performance_management_system.access_control.dto.AccessControlDtos.PermissionMappingsRequest;
import com.pms.performance_management_system.access_control.dto.AccessControlDtos.ResourceRequest;
import com.pms.performance_management_system.access_control.dto.AccessControlDtos.RoleCreateRequest;
import com.pms.performance_management_system.access_control.dto.AccessControlDtos.RoleUpdateRequest;
import com.pms.performance_management_system.access_control.repository.AccessControlRepository;
import com.pms.performance_management_system.access_control.service.AccessControlService;
import com.pms.performance_management_system.common.Db.Row;
import com.pms.performance_management_system.common.audit.AuditLog;
import com.pms.performance_management_system.common.exception_handling.BusinessRuleException;
import com.pms.performance_management_system.common.exception_handling.ConflictException;
import com.pms.performance_management_system.common.exception_handling.ResourceNotFoundException;
import com.pms.performance_management_system.common.security.CurrentUser;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class AccessControlServiceTest {

    private final AccessControlRepository repository = org.mockito.Mockito.mock(AccessControlRepository.class);
    private final CurrentUser currentUser = org.mockito.Mockito.mock(CurrentUser.class);
    private final AuditLog audit = org.mockito.Mockito.mock(AuditLog.class);
    private final AccessControlService service = new AccessControlService(repository, currentUser, audit);

    @Test
    void pagesRolesWithEscapedSearchAndSafePagination() {
        when(repository.countRoles("%ops!_!%%")).thenReturn(1L);
        when(repository.roles("%ops!_!%%", 100, 0L)).thenReturn(List.of(new Row(Map.of(
                "role_id", 2L,
                "role_code", "OPS",
                "role_name", "Operations",
                "is_active", true,
                "is_system_role", false,
                "employee_count", 3L
        ))));

        var result = service.roles("ops_%", -1, 500);

        assertThat(result.page()).isZero();
        assertThat(result.size()).isEqualTo(100);
        assertThat(result.total()).isEqualTo(1);
        assertThat(result.items().get(0).employeeCount()).isEqualTo(3);
    }

    @Test
    void createsRoleAndNormalizesItsCode() {
        when(repository.countRoleCode("OPS", null)).thenReturn(0L);
        when(repository.countRoleName("Operations", null)).thenReturn(0L);
        when(repository.insertRole("OPS", "Operations", null, 7L)).thenReturn(4L);
        when(currentUser.userId()).thenReturn(7L);
        when(repository.role(4L, false)).thenReturn(Optional.of(new Row(Map.of(
                "role_id", 4L,
                "role_code", "OPS",
                "role_name", "Operations",
                "is_active", true,
                "is_system_role", false
        ))));

        var result = service.createRole(new RoleCreateRequest("ops", "Operations", " "));

        assertThat(result.code()).isEqualTo("OPS");
        assertThat(result.description()).isNull();
        verify(audit).record("ROLE", 4L, "CREATE", 7L, "roleCode=OPS");
    }

    @Test
    void rejectsDuplicateRoleCodesAndNames() {
        when(repository.countRoleCode("OPS", null)).thenReturn(1L);
        assertThatThrownBy(() -> service.createRole(new RoleCreateRequest("ops", "Operations", null)))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("role code");

        when(repository.countRoleCode("OPS", null)).thenReturn(0L);
        when(repository.countRoleName("Operations", null)).thenReturn(1L);
        assertThatThrownBy(() -> service.createRole(new RoleCreateRequest("ops", "Operations", null)))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("role name");
    }

    @Test
    void updatesRoleOnlyWhenItsDetailsChange() {
        Row original = new Row(Map.of(
                "role_id", 4L,
                "role_code", "OPS",
                "role_name", "Operations",
                "description", "Before",
                "is_active", true,
                "is_system_role", false
        ));
        when(repository.role(4L, true)).thenReturn(Optional.of(original));
        when(repository.role(4L, false)).thenReturn(Optional.of(original));
        when(repository.countRoleName("Operations", 4L)).thenReturn(0L);
        when(repository.countRoleName("Operations Team", 4L)).thenReturn(0L);
        when(repository.employeeCountForRole(4L)).thenReturn(2L);
        when(currentUser.userId()).thenReturn(7L);

        service.updateRole(4L, new RoleUpdateRequest("Operations", "Before"));
        service.updateRole(4L, new RoleUpdateRequest("Operations Team", "After"));

        verify(repository, never()).updateRole(4L, "Operations", "Before", 7L);
        verify(repository).updateRole(4L, "Operations Team", "After", 7L);
        verify(audit).record("ROLE", 4L, "UPDATE", 7L, "Role details updated");
    }

    @Test
    void rejectsDuplicateRoleNameDuringUpdate() {
        when(repository.role(4L, true)).thenReturn(Optional.of(new Row(Map.of(
                "role_id", 4L,
                "role_code", "OPS",
                "role_name", "Operations",
                "is_active", true,
                "is_system_role", false
        ))));
        when(repository.countRoleName("Support", 4L)).thenReturn(1L);

        assertThatThrownBy(() -> service.updateRole(4L, new RoleUpdateRequest("Support", null)))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void rejectsMalformedCodesAndEmptyRequiredNames() {
        assertThatThrownBy(() -> service.createRole(new RoleCreateRequest("1BAD", "Role", null)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Code");
        assertThatThrownBy(() -> service.createRole(new RoleCreateRequest("OPS", " ", null)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Role name");
        assertThatThrownBy(() -> service.createRole(new RoleCreateRequest(null, "Role", null)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Code");
    }

    @Test
    void escapesNullSearchAndRejectsUnsafeResourceRoutes() {
        when(repository.countRoles("%%")).thenReturn(0L);
        when(repository.roles("%%", 1, 0L)).thenReturn(List.of());
        assertThat(service.roles(null, 0, 0).items()).isEmpty();

        assertThatThrownBy(() -> service.createResource(
                new ResourceRequest("OPS", "Operations", null, "//bad", 0, false)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("route");
        assertThatThrownBy(() -> service.createResource(
                new ResourceRequest("OPS", "Operations", null, "/bad..path", 0, false)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("route");
    }

    @Test
    void refusesToDeactivateSystemRoles() {
        when(repository.role(1L, true)).thenReturn(Optional.of(new Row(Map.of(
                "role_id", 1L,
                "role_code", "HR_ADMIN",
                "is_active", true,
                "is_system_role", true
        ))));

        assertThatThrownBy(() -> service.setRoleActive(1L, new ActiveRequest(false)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("System roles");

        verify(repository, never()).setRoleActive(anyLong(), org.mockito.ArgumentMatchers.anyBoolean(), anyLong());
    }

    @Test
    void deactivatesNonSystemRoleAndAuditsTheChange() {
        Row role = new Row(Map.of(
                "role_id", 4L,
                "role_code", "OPS",
                "role_name", "Operations",
                "is_active", true,
                "is_system_role", false
        ));
        Row deactivatedRole = new Row(Map.of(
                "role_id", 4L,
                "role_code", "OPS",
                "role_name", "Operations",
                "is_active", false,
                "is_system_role", false
        ));
        when(repository.role(4L, true)).thenReturn(Optional.of(role));
        when(repository.role(4L, false)).thenReturn(Optional.of(deactivatedRole));
        when(repository.employeeCountForRole(4L)).thenReturn(1L);
        when(currentUser.userId()).thenReturn(7L);

        var result = service.setRoleActive(4L, new ActiveRequest(false));

        assertThat(result.active()).isFalse();
        verify(repository).setRoleActive(4L, false, 7L);
        verify(audit).record("ROLE", 4L, "DEACTIVATE", 7L, "roleCode=OPS");
    }

    @Test
    void activatesAnInactiveNonSystemRole() {
        Row inactive = new Row(Map.of(
                "role_id", 4L,
                "role_code", "OPS",
                "role_name", "Operations",
                "is_active", false,
                "is_system_role", false
        ));
        Row active = new Row(Map.of(
                "role_id", 4L,
                "role_code", "OPS",
                "role_name", "Operations",
                "is_active", true,
                "is_system_role", false
        ));
        when(repository.role(4L, true)).thenReturn(Optional.of(inactive));
        when(repository.role(4L, false)).thenReturn(Optional.of(active));
        when(repository.employeeCountForRole(4L)).thenReturn(1L);
        when(currentUser.userId()).thenReturn(7L);

        assertThat(service.setRoleActive(4L, new ActiveRequest(true)).active()).isTrue();
        verify(repository).setRoleActive(4L, true, 7L);
    }

    @Test
    void createsResourceAndListsItsAssociatedPermissions() {
        when(repository.countResourceCode("REVIEWS", null)).thenReturn(0L);
        when(repository.countResourceName("Review Form", null)).thenReturn(0L);
        when(repository.countResourcePath("/reviews", null)).thenReturn(0L);
        when(repository.insertResource("REVIEWS", "Review Form", null, "/reviews", 5, true, 7L))
                .thenReturn(12L);
        when(currentUser.userId()).thenReturn(7L);
        when(repository.resourceWithPermissions(12L)).thenReturn(Optional.of(new Row(Map.of(
                "resource_id", 12L,
                "resource_code", "REVIEWS",
                "resource_name", "Review Form",
                "route_path", "/reviews",
                "display_order", 5,
                "show_in_menu", true,
                "is_active", true,
                "is_system_resource", false,
                "permission_codes", "EDIT,VIEW"
        ))));

        var result = service.createResource(new ResourceRequest(
                "reviews", "Review Form", " ", "/reviews", 5, true
        ));

        assertThat(result.code()).isEqualTo("REVIEWS");
        assertThat(result.permissions()).containsExactly("EDIT", "VIEW");
        verify(audit).record("RESOURCE", 12L, "CREATE", 7L, "resourceCode=REVIEWS");
    }

    @Test
    void rejectsDuplicateResourceIdentityFields() {
        when(repository.countResourceCode("REVIEWS", null)).thenReturn(1L);
        assertThatThrownBy(() -> service.createResource(
                new ResourceRequest("reviews", "Review Form", null, "/reviews", 5, true)))
                .isInstanceOf(ConflictException.class);

        when(repository.countResourceCode("REVIEWS", null)).thenReturn(0L);
        when(repository.countResourceName("Review Form", null)).thenReturn(0L);
        when(repository.countResourcePath("/reviews", null)).thenReturn(1L);
        assertThatThrownBy(() -> service.createResource(
                new ResourceRequest("reviews", "Review Form", null, "/reviews", 5, true)))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void resourceListBoundsPageSizeAndHandlesEmptyPermissionSet() {
        when(repository.countResources("%%")).thenReturn(0L);
        when(repository.resources("%%", 1, 3L)).thenReturn(List.of(new Row(Map.of(
                "resource_id", 12L,
                "resource_code", "REVIEWS",
                "resource_name", "Review Form",
                "route_path", "/reviews",
                "display_order", 5,
                "show_in_menu", true,
                "is_active", false,
                "is_system_resource", false
        ))));

        var result = service.resources("", 3, 0);

        assertThat(result.page()).isEqualTo(3);
        assertThat(result.size()).isEqualTo(1);
        assertThat(result.items().get(0).permissions()).isEmpty();
    }

    @Test
    void updatesResourceAndAuditsChangedFields() {
        Row resource = new Row(Map.of(
                "resource_id", 12L,
                "resource_code", "REVIEWS",
                "resource_name", "Review Form",
                "route_path", "/reviews",
                "display_order", 5,
                "show_in_menu", true,
                "is_active", true,
                "is_system_resource", false
        ));
        when(repository.resource(12L, true)).thenReturn(Optional.of(resource));
        when(repository.countResourceCode("REVIEWS", 12L)).thenReturn(0L);
        when(repository.countResourceName("Review Workspace", 12L)).thenReturn(0L);
        when(repository.countResourcePath("/review-workspace", 12L)).thenReturn(0L);
        when(repository.resourceWithPermissions(12L)).thenReturn(Optional.of(new Row(Map.of(
                "resource_id", 12L,
                "resource_code", "REVIEWS",
                "resource_name", "Review Workspace",
                "route_path", "/review-workspace",
                "display_order", 6,
                "show_in_menu", false,
                "is_active", true,
                "is_system_resource", false
        ))));
        when(currentUser.userId()).thenReturn(7L);

        var result = service.updateResource(12L, new ResourceRequest(
                "REVIEWS", "Review Workspace", "Updated", "/review-workspace", 6, false
        ));

        assertThat(result.name()).isEqualTo("Review Workspace");
        verify(repository).updateResource(
                12L, "Review Workspace", "Updated", "/review-workspace", 6, false, 7L);
        verify(audit).record("RESOURCE", 12L, "UPDATE", 7L, "resourceCode=REVIEWS");
    }

    @Test
    void detectsNoOpAndEveryEditableResourceFieldChange() {
        Row existing = new Row(Map.of(
                "resource_id", 12L,
                "resource_code", "REVIEWS",
                "resource_name", "Review Form",
                "description", "Original",
                "route_path", "/reviews",
                "display_order", 5,
                "show_in_menu", true,
                "is_active", true,
                "is_system_resource", false
        ));
        when(repository.resource(12L, true)).thenReturn(Optional.of(existing));
        when(repository.countResourceCode("REVIEWS", 12L)).thenReturn(0L);
        when(repository.countResourceName(anyString(), eq(12L))).thenReturn(0L);
        when(repository.countResourcePath(anyString(), eq(12L))).thenReturn(0L);
        when(repository.resourceWithPermissions(12L)).thenReturn(Optional.of(new Row(Map.of(
                "resource_id", 12L,
                "resource_code", "REVIEWS",
                "resource_name", "Review Form",
                "route_path", "/reviews",
                "display_order", 5,
                "show_in_menu", true,
                "is_active", true,
                "is_system_resource", false
        ))));
        when(currentUser.userId()).thenReturn(7L);

        service.updateResource(12L, new ResourceRequest(
                "REVIEWS", "Review Form", "Original", "/reviews", 5, true));
        service.updateResource(12L, new ResourceRequest(
                "REVIEWS", "Review Form", "Changed", "/reviews", 5, true));
        service.updateResource(12L, new ResourceRequest(
                "REVIEWS", "Review Form", "Original", "/reviews/new", 5, true));
        service.updateResource(12L, new ResourceRequest(
                "REVIEWS", "Review Form", "Original", "/reviews", 6, true));
        service.updateResource(12L, new ResourceRequest(
                "REVIEWS", "Review Form", "Original", "/reviews", 5, false));

        verify(repository, never()).updateResource(12L, "Review Form", "Original", "/reviews", 5, true, 7L);
        verify(repository).updateResource(12L, "Review Form", "Changed", "/reviews", 5, true, 7L);
        verify(repository).updateResource(12L, "Review Form", "Original", "/reviews/new", 5, true, 7L);
        verify(repository).updateResource(12L, "Review Form", "Original", "/reviews", 6, true, 7L);
        verify(repository).updateResource(12L, "Review Form", "Original", "/reviews", 5, false, 7L);
    }

    @Test
    void refusesToDeactivateSystemResource() {
        when(repository.resource(12L, true)).thenReturn(Optional.of(new Row(Map.of(
                "resource_id", 12L,
                "resource_code", "ACCESS_CONTROL",
                "is_system_resource", true,
                "is_active", true
        ))));

        assertThatThrownBy(() -> service.setResourceActive(12L, new ActiveRequest(false)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("System administration resources");
    }

    @Test
    void deactivatesNonSystemResourceAndAuditsTheChange() {
        Row resource = new Row(Map.of(
                "resource_id", 12L,
                "resource_code", "REVIEWS",
                "is_system_resource", false,
                "is_active", true
        ));
        when(repository.resource(12L, true)).thenReturn(Optional.of(resource));
        when(repository.resourceWithPermissions(12L)).thenReturn(Optional.of(new Row(Map.of(
                "resource_id", 12L,
                "resource_code", "REVIEWS",
                "resource_name", "Review Form",
                "route_path", "/reviews",
                "display_order", 5,
                "show_in_menu", true,
                "is_active", false,
                "is_system_resource", false
        ))));
        when(currentUser.userId()).thenReturn(7L);

        assertThat(service.setResourceActive(12L, new ActiveRequest(false)).active()).isFalse();
        verify(repository).setResourceActive(12L, false, 7L);
        verify(audit).record("RESOURCE", 12L, "DEACTIVATE", 7L, "resourceCode=REVIEWS");
    }

    @Test
    void readsRolePermissionMatrixGroupedByResource() {
        when(repository.role(4L, false)).thenReturn(Optional.of(new Row(Map.of(
                "role_id", 4L,
                "role_code", "OPS",
                "role_name", "Operations",
                "is_active", true,
                "is_system_role", false
        ))));
        when(repository.permissionsForRole(4L)).thenReturn(List.of(
                new Row(Map.of(
                        "resource_id", 10L,
                        "resource_code", "CYCLES",
                        "resource_name", "Cycles",
                        "resource_active", true,
                        "permission_id", 1L,
                        "permission_code", "VIEW",
                        "permission_name", "View",
                        "permission_active", true,
                        "granted", true
                )),
                new Row(Map.of(
                        "resource_id", 10L,
                        "resource_code", "CYCLES",
                        "resource_name", "Cycles",
                        "resource_active", true,
                        "permission_id", 2L,
                        "permission_code", "EDIT",
                        "permission_name", "Edit",
                        "permission_active", false,
                        "granted", false
                )),
                new Row(Map.of(
                        "resource_id", 11L,
                        "resource_code", "REPORTS",
                        "resource_name", "Reports",
                        "resource_active", false,
                        "permission_id", 1L,
                        "permission_code", "VIEW",
                        "permission_name", "View",
                        "permission_active", true,
                        "granted", false
                ))
        ));

        var result = service.rolePermissions(4L);

        assertThat(result.resources()).hasSize(2);
        assertThat(result.resources().get(0).permissions()).hasSize(2);
        assertThat(result.resources().get(1).active()).isFalse();
    }

    @Test
    void returnsEmployeeRoleAssignmentsAndReportsMissingEmployees() {
        when(repository.employee(5L, false)).thenReturn(Optional.of(new Row(Map.of(
                "employee_id", 5L
        ))));
        when(repository.employeeRoles(5L)).thenReturn(List.of(new Row(Map.of(
                "employee_id", 5L,
                "employee_code", "EMP005",
                "employee_name", "Test Employee",
                "employment_status", "ACTIVE",
                "role_id", 2L,
                "role_code", "EMPLOYEE",
                "role_name", "Employee",
                "role_active", true,
                "assigned", true
        ))));

        assertThat(service.employeeRoles(5L).roles().get(0).assigned()).isTrue();

        when(repository.employee(6L, false)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.employeeRoles(6L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void replacesEmployeeRoleAssignmentsAndAuditsAddedRoles() {
        when(repository.employee(5L, true)).thenReturn(Optional.of(new Row(Map.of(
                "employee_id", 5L,
                "employment_status", "ACTIVE"
        ))));
        when(repository.employee(5L, false)).thenReturn(Optional.of(new Row(Map.of(
                "employee_id", 5L
        ))));
        when(repository.assignedRoleCodesForEmployee(5L)).thenReturn(List.of("EMPLOYEE"));
        when(repository.activeRoleByCode("EMPLOYEE", true)).thenReturn(Optional.of(new Row(Map.of(
                "role_id", 2L,
                "role_code", "EMPLOYEE",
                "is_active", true
        ))));
        when(repository.activeRoleByCode("HR_ADMIN", true)).thenReturn(Optional.of(new Row(Map.of(
                "role_id", 1L,
                "role_code", "HR_ADMIN",
                "is_active", true
        ))));
        when(repository.lockHrAdminRole()).thenReturn(Optional.of(new Row(Map.of("role_id", 1L))));
        when(repository.employeeRoles(5L)).thenReturn(List.of(new Row(Map.of(
                "employee_id", 5L,
                "employee_code", "EMP005",
                "employee_name", "Test Employee",
                "employment_status", "ACTIVE",
                "role_id", 1L,
                "role_code", "HR_ADMIN",
                "role_name", "HR Administrator",
                "role_active", true,
                "assigned", true
        ))));
        when(currentUser.userId()).thenReturn(7L);

        var result = service.updateEmployeeRoles(5L, List.of("employee", "hr_admin"));

        assertThat(result.roles()).hasSize(1);
        verify(repository).deactivateEmployeeRoles(5L, 7L);
        verify(repository).activateEmployeeRole(5L, 2L, 7L);
        verify(repository).activateEmployeeRole(5L, 1L, 7L);
        verify(audit).record("EMPLOYEE", 5L, "ROLES", 7L,
                "removed=; added=HR_ADMIN");
    }

    @Test
    void rejectsDuplicateOrMissingRoleAssignments() {
        when(repository.employee(5L, true)).thenReturn(Optional.of(new Row(Map.of(
                "employee_id", 5L,
                "employment_status", "ACTIVE"
        ))));
        assertThatThrownBy(() -> service.updateEmployeeRoles(5L, List.of("EMPLOYEE", "employee")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Duplicate");
        assertThatThrownBy(() -> service.updateEmployeeRoles(5L, List.of()))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("At least one role");
    }

    @Test
    void rejectsDuplicatePermissionPairsBeforeChangingMappings() {
        when(repository.role(3L, true)).thenReturn(Optional.of(new Row(Map.of(
                "role_id", 3L,
                "role_code", "REVIEWER",
                "role_name", "Reviewer",
                "is_active", true,
                "is_system_role", false
        ))));
        PermissionGrant duplicate = new PermissionGrant(8L, 2L);

        assertThatThrownBy(() -> service.updateRolePermissions(
                3L,
                new PermissionMappingsRequest(List.of(duplicate, duplicate))
        ))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Duplicate");

        verify(repository, never()).deactivateRolePermissions(anyLong(), anyLong());
    }

    @Test
    void keepsViewAndEditOnAccessControlForHrAdmin() {
        when(repository.role(1L, true)).thenReturn(Optional.of(new Row(Map.of(
                "role_id", 1L,
                "role_code", "HR_ADMIN",
                "role_name", "HR Administrator",
                "is_active", true,
                "is_system_role", true
        ))));
        when(repository.resource(10L, true)).thenReturn(Optional.of(new Row(Map.of(
                "resource_id", 10L,
                "resource_code", "ACCESS_CONTROL",
                "is_active", true
        ))));
        when(repository.permission(20L, true)).thenReturn(Optional.of(new Row(Map.of(
                "permission_id", 20L,
                "permission_code", "VIEW",
                "is_active", true
        ))));

        assertThatThrownBy(() -> service.updateRolePermissions(
                1L,
                new PermissionMappingsRequest(List.of(new PermissionGrant(10L, 20L)))
        ))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("VIEW and EDIT");

        verify(repository, never()).deactivateRolePermissions(anyLong(), anyLong());
    }

    @Test
    void persistsPermissionChangesAndRecordsAnAuditEntry() {
        Row hrRole = new Row(Map.of(
                "role_id", 1L,
                "role_code", "HR_ADMIN",
                "role_name", "HR Administrator",
                "is_active", true,
                "is_system_role", true
        ));
        when(repository.role(1L, true)).thenReturn(Optional.of(hrRole));
        when(repository.role(1L, false)).thenReturn(Optional.of(hrRole));
        when(repository.resource(10L, true)).thenReturn(Optional.of(new Row(Map.of(
                "resource_id", 10L,
                "resource_code", "ACCESS_CONTROL",
                "is_active", true
        ))));
        when(repository.permission(20L, true)).thenReturn(Optional.of(new Row(Map.of(
                "permission_id", 20L,
                "permission_code", "VIEW",
                "is_active", true
        ))));
        when(repository.permission(21L, true)).thenReturn(Optional.of(new Row(Map.of(
                "permission_id", 21L,
                "permission_code", "EDIT",
                "is_active", true
        ))));
        when(repository.activeRolePermissionCodes(1L)).thenReturn(List.of());
        when(repository.permissionsForRole(1L)).thenReturn(List.of());
        when(currentUser.userId()).thenReturn(7L);

        var result = service.updateRolePermissions(
                1L,
                new PermissionMappingsRequest(List.of(
                        new PermissionGrant(10L, 20L),
                        new PermissionGrant(10L, 21L)
                ))
        );

        assertThat(result.roleCode()).isEqualTo("HR_ADMIN");
        verify(repository).deactivateRolePermissions(1L, 7L);
        verify(repository).activateRolePermission(1L, 10L, 20L, 7L);
        verify(repository).activateRolePermission(1L, 10L, 21L, 7L);
        verify(audit).record("ROLE", 1L, "PERMISSIONS", 7L,
                "added=ACCESS_CONTROL:EDIT,ACCESS_CONTROL:VIEW; removed=");
    }

    @Test
    void preventsRemovingTheLastEnabledHrAdminRoleAssignment() {
        when(repository.employee(5L, true)).thenReturn(Optional.of(new Row(Map.of(
                "employee_id", 5L,
                "employment_status", "ACTIVE"
        ))));
        when(repository.assignedRoleCodesForEmployee(5L)).thenReturn(List.of("EMPLOYEE", "HR_ADMIN"));
        when(repository.activeRoleByCode("EMPLOYEE", true)).thenReturn(Optional.of(new Row(Map.of(
                "role_id", 2L,
                "role_code", "EMPLOYEE",
                "is_active", true
        ))));
        when(repository.lockHrAdminRole()).thenReturn(Optional.of(new Row(Map.of("role_id", 1L))));
        when(repository.hasEnabledHumanAccount(5L)).thenReturn(true);
        when(repository.countOtherEnabledHrAdmins(5L)).thenReturn(0L);

        assertThatThrownBy(() -> service.updateEmployeeRoles(5L, List.of("EMPLOYEE")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("At least one enabled HR administrator");

        verify(repository, never()).deactivateEmployeeRoles(anyLong(), anyLong());
    }
}
