-- The employee API checks EMPLOYEE:VIEW / CREATE / EDIT, which did not exist in the RBAC data.
INSERT INTO resource_master
(resource_code, resource_name, description, route_path, display_order, show_in_menu)
VALUES
    ('EMPLOYEE', 'Employees', 'Employee master: details, reviewers and status', '/hr/employees', 25, TRUE);

INSERT INTO role_resource_permission (role_id, resource_id, permission_id)
SELECT r.role_id, rs.resource_id, p.permission_id
FROM role_master r
         JOIN resource_master rs ON rs.resource_code = 'EMPLOYEE'
         JOIN permission_master p ON p.permission_code IN ('VIEW', 'CREATE', 'EDIT')
WHERE r.role_code = 'HR_ADMIN';