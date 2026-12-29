package com.pms.performance_management_system.access_control.repository;

import com.pms.performance_management_system.common.Db.Db;
import com.pms.performance_management_system.common.Db.Row;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class AccessControlRepository {

    private final Db db;

    public long countRoles(String like) {
        return db.count("""
                SELECT COUNT(*) AS n FROM role_master
                WHERE role_code LIKE ? ESCAPE '!' OR role_name LIKE ? ESCAPE '!'
                """, like, like);
    }

    public List<Row> roles(String like, int size, long offset) {
        return db.list("""
                SELECT r.role_id, r.role_code, r.role_name, r.description, r.is_system_role, r.is_active,
                       COUNT(DISTINCT m.employee_id) AS employee_count
                FROM role_master r
                LEFT JOIN employee_role_mapping m ON m.role_id = r.role_id AND m.is_active = TRUE
                WHERE r.role_code LIKE ? ESCAPE '!' OR r.role_name LIKE ? ESCAPE '!'
                GROUP BY r.role_id, r.role_code, r.role_name, r.description, r.is_system_role, r.is_active
                ORDER BY r.role_name, r.role_id LIMIT ? OFFSET ?
                """, like, like, size, offset);
    }

    public Optional<Row> role(long id, boolean lock) {
        return db.find("SELECT * FROM role_master WHERE role_id = ?" + (lock ? " FOR UPDATE" : ""), id);
    }

    public long employeeCountForRole(long roleId) {
        return db.count("""
                SELECT COUNT(DISTINCT employee_id) AS n
                FROM employee_role_mapping WHERE role_id = ? AND is_active = TRUE
                """, roleId);
    }

    public long countRoleCode(String code, Long exceptId) {
        return db.count("""
                SELECT COUNT(*) AS n FROM role_master
                WHERE role_code = ? AND (? IS NULL OR role_id <> ?)
                """, code, exceptId, exceptId);
    }

    public long countRoleName(String name, Long exceptId) {
        return db.count("""
                SELECT COUNT(*) AS n FROM role_master
                WHERE role_name = ? AND (? IS NULL OR role_id <> ?)
                """, name, exceptId, exceptId);
    }

    public long insertRole(String code, String name, String description, long actor) {
        return db.insert("""
                INSERT INTO role_master (role_code, role_name, description, is_active, created_by)
                VALUES (?, ?, ?, TRUE, ?)
                """, code, name, description, actor);
    }

    public void updateRole(long id, String name, String description, long actor) {
        db.update("""
                UPDATE role_master SET role_name = ?, description = ?, modified_at = CURRENT_TIMESTAMP(6),
                    modified_by = ? WHERE role_id = ?
                """, name, description, actor, id);
    }

    public void setRoleActive(long id, boolean active, long actor) {
        db.update("""
                UPDATE role_master SET is_active = ?, modified_at = CURRENT_TIMESTAMP(6), modified_by = ?
                WHERE role_id = ?
                """, active, actor, id);
    }

    public long countResources(String like) {
        return db.count("""
                SELECT COUNT(*) AS n FROM resource_master
                WHERE resource_code LIKE ? ESCAPE '!' OR resource_name LIKE ? ESCAPE '!'
                """, like, like);
    }

    public List<Row> resources(String like, int size, long offset) {
        return db.list("""
                SELECT rs.resource_id, rs.resource_code, rs.resource_name, rs.description, rs.route_path,
                       rs.display_order, rs.show_in_menu, rs.is_active, rs.is_system_resource,
                       GROUP_CONCAT(DISTINCT p.permission_code ORDER BY p.permission_code SEPARATOR ',')
                           AS permission_codes
                FROM resource_master rs
                LEFT JOIN role_resource_permission rrp ON rrp.resource_id = rs.resource_id AND rrp.is_active = TRUE
                LEFT JOIN permission_master p ON p.permission_id = rrp.permission_id AND p.is_active = TRUE
                WHERE rs.resource_code LIKE ? ESCAPE '!' OR rs.resource_name LIKE ? ESCAPE '!'
                GROUP BY rs.resource_id, rs.resource_code, rs.resource_name, rs.description, rs.route_path,
                         rs.display_order, rs.show_in_menu, rs.is_active, rs.is_system_resource
                ORDER BY rs.display_order, rs.resource_name, rs.resource_id LIMIT ? OFFSET ?
                """, like, like, size, offset);
    }

    public Optional<Row> resource(long id, boolean lock) {
        return db.find("SELECT * FROM resource_master WHERE resource_id = ?" + (lock ? " FOR UPDATE" : ""), id);
    }

    public Optional<Row> resourceWithPermissions(long id) {
        return db.find("""
                SELECT rs.resource_id, rs.resource_code, rs.resource_name, rs.description, rs.route_path,
                       rs.display_order, rs.show_in_menu, rs.is_active, rs.is_system_resource,
                       GROUP_CONCAT(DISTINCT p.permission_code ORDER BY p.permission_code SEPARATOR ',')
                           AS permission_codes
                FROM resource_master rs
                LEFT JOIN role_resource_permission rrp ON rrp.resource_id = rs.resource_id AND rrp.is_active = TRUE
                LEFT JOIN permission_master p ON p.permission_id = rrp.permission_id AND p.is_active = TRUE
                WHERE rs.resource_id = ?
                GROUP BY rs.resource_id, rs.resource_code, rs.resource_name, rs.description, rs.route_path,
                         rs.display_order, rs.show_in_menu, rs.is_active, rs.is_system_resource
                """, id);
    }

    public long countResourceCode(String code, Long exceptId) {
        return db.count("""
                SELECT COUNT(*) AS n FROM resource_master
                WHERE resource_code = ? AND (? IS NULL OR resource_id <> ?)
                """, code, exceptId, exceptId);
    }

    public long countResourceName(String name, Long exceptId) {
        return db.count("""
                SELECT COUNT(*) AS n FROM resource_master
                WHERE resource_name = ? AND (? IS NULL OR resource_id <> ?)
                """, name, exceptId, exceptId);
    }

    public long countResourcePath(String path, Long exceptId) {
        return db.count("""
                SELECT COUNT(*) AS n FROM resource_master
                WHERE route_path = ? AND (? IS NULL OR resource_id <> ?)
                """, path, exceptId, exceptId);
    }

    public long insertResource(String code, String name, String description, String routePath,
                               int order, boolean showInMenu, long actor) {
        return db.insert("""
                INSERT INTO resource_master (resource_code, resource_name, description, route_path,
                    display_order, show_in_menu, is_active, created_by)
                VALUES (?, ?, ?, ?, ?, ?, TRUE, ?)
                """, code, name, description, routePath, order, showInMenu, actor);
    }

    public void updateResource(long id, String name, String description, String routePath,
                               int order, boolean showInMenu, long actor) {
        db.update("""
                UPDATE resource_master SET resource_name = ?, description = ?, route_path = ?,
                    display_order = ?, show_in_menu = ?, modified_at = CURRENT_TIMESTAMP(6), modified_by = ?
                WHERE resource_id = ?
                """, name, description, routePath, order, showInMenu, actor, id);
    }

    public void setResourceActive(long id, boolean active, long actor) {
        db.update("""
                UPDATE resource_master SET is_active = ?, modified_at = CURRENT_TIMESTAMP(6), modified_by = ?
                WHERE resource_id = ?
                """, active, actor, id);
    }

    public List<Row> permissionsForRole(long roleId) {
        return db.list("""
                SELECT rs.resource_id, rs.resource_code, rs.resource_name, rs.description,
                       rs.is_active AS resource_active, p.permission_id, p.permission_code,
                       p.permission_name, p.is_active AS permission_active,
                       COALESCE(rrp.is_active, FALSE) AS granted
                FROM resource_master rs
                CROSS JOIN permission_master p
                LEFT JOIN role_resource_permission rrp
                    ON rrp.role_id = ? AND rrp.resource_id = rs.resource_id
                   AND rrp.permission_id = p.permission_id
                ORDER BY rs.display_order, rs.resource_name, p.permission_code
                """, roleId);
    }

    public List<Row> activeRolePermissionCodes(long roleId) {
        return db.list("""
                SELECT rs.resource_code, p.permission_code
                FROM role_resource_permission rrp
                JOIN resource_master rs ON rs.resource_id = rrp.resource_id
                JOIN permission_master p ON p.permission_id = rrp.permission_id
                WHERE rrp.role_id = ? AND rrp.is_active = TRUE
                ORDER BY rs.resource_code, p.permission_code
                """, roleId);
    }

    public Optional<Row> permission(long id, boolean lock) {
        return db.find("SELECT * FROM permission_master WHERE permission_id = ?" + (lock ? " FOR UPDATE" : ""), id);
    }

    public void deactivateRolePermissions(long roleId, long actor) {
        db.update("""
                UPDATE role_resource_permission SET is_active = FALSE, modified_at = CURRENT_TIMESTAMP(6),
                    modified_by = ? WHERE role_id = ? AND is_active = TRUE
                """, actor, roleId);
    }

    public void activateRolePermission(long roleId, long resourceId, long permissionId, long actor) {
        db.update("""
                INSERT INTO role_resource_permission
                    (role_id, resource_id, permission_id, is_active, created_by, modified_by, modified_at)
                VALUES (?, ?, ?, TRUE, ?, ?, CURRENT_TIMESTAMP(6))
                ON DUPLICATE KEY UPDATE is_active = TRUE, modified_at = CURRENT_TIMESTAMP(6), modified_by = ?
                """, roleId, resourceId, permissionId, actor, actor, actor);
    }

    public Optional<Row> employee(long id, boolean lock) {
        return db.find("SELECT * FROM employee WHERE employee_id = ?" + (lock ? " FOR UPDATE" : ""), id);
    }

    public void lockHumanAccountForEmployee(long employeeId) {
        db.find("""
                SELECT user_id FROM app_user
                WHERE employee_id = ? AND account_type = 'HUMAN' FOR UPDATE
                """, employeeId);
    }

    public List<Row> employeeRoles(long employeeId) {
        return db.list("""
                SELECT e.employee_id, e.employee_code, CONCAT(e.first_name, ' ', e.last_name) AS employee_name,
                       e.employment_status, r.role_id, r.role_code, r.role_name, r.is_active AS role_active,
                       COALESCE(m.is_active, FALSE) AS assigned
                FROM employee e
                CROSS JOIN role_master r
                LEFT JOIN employee_role_mapping m
                    ON m.employee_id = e.employee_id AND m.role_id = r.role_id
                WHERE e.employee_id = ?
                ORDER BY r.role_name, r.role_id
                """, employeeId);
    }

    public List<String> assignedRoleCodesForEmployee(long employeeId) {
        return db.list("""
                SELECT r.role_code FROM employee_role_mapping m
                JOIN role_master r ON r.role_id = m.role_id
                WHERE m.employee_id = ? AND m.is_active = TRUE
                ORDER BY r.role_code
                """, employeeId).stream().map(row -> row.str("role_code")).toList();
    }

    public Optional<Row> activeRoleByCode(String code, boolean lock) {
        return db.find("""
                SELECT * FROM role_master WHERE role_code = ? AND is_active = TRUE
                """ + (lock ? " FOR UPDATE" : ""), code);
    }

    public void deactivateEmployeeRoles(long employeeId, long actor) {
        db.update("""
                UPDATE employee_role_mapping SET is_active = FALSE, modified_at = CURRENT_TIMESTAMP(6),
                    modified_by = ? WHERE employee_id = ? AND is_active = TRUE
                """, actor, employeeId);
    }

    public void activateEmployeeRole(long employeeId, long roleId, long actor) {
        db.update("""
                INSERT INTO employee_role_mapping
                    (employee_id, role_id, is_active, created_by, modified_by, modified_at)
                VALUES (?, ?, TRUE, ?, ?, CURRENT_TIMESTAMP(6))
                ON DUPLICATE KEY UPDATE is_active = TRUE, modified_at = CURRENT_TIMESTAMP(6), modified_by = ?
                """, employeeId, roleId, actor, actor, actor);
    }

    public Optional<Row> lockHrAdminRole() {
        return db.find("SELECT * FROM role_master WHERE role_code = 'HR_ADMIN' FOR UPDATE");
    }

    public long countOtherEnabledHrAdmins(long employeeId) {
        return db.count("""
                SELECT COUNT(DISTINCT u.user_id) AS n
                FROM app_user u
                JOIN employee_role_mapping m ON m.employee_id = u.employee_id AND m.is_active = TRUE
                JOIN role_master r ON r.role_id = m.role_id AND r.is_active = TRUE
                JOIN employee e ON e.employee_id = u.employee_id AND e.employment_status = 'ACTIVE'
                WHERE u.account_type = 'HUMAN' AND u.is_enabled = TRUE
                  AND u.employee_id <> ? AND r.role_code = 'HR_ADMIN'
                """, employeeId);
    }

    public boolean hasEnabledHumanAccount(long employeeId) {
        return db.count("""
                SELECT COUNT(*) AS n FROM app_user
                WHERE employee_id = ? AND account_type = 'HUMAN' AND is_enabled = TRUE
                """, employeeId) > 0;
    }
}
