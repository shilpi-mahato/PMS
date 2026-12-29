ALTER TABLE resource_master
    ADD COLUMN is_system_resource BOOLEAN NOT NULL DEFAULT FALSE;

UPDATE role_master
SET is_system_role = TRUE
WHERE role_code IN ('HR_ADMIN', 'EMPLOYEE');

UPDATE resource_master
SET is_system_resource = TRUE
WHERE resource_code IN ('ACCESS_CONTROL', 'USER_ADMIN', 'EMPLOYEE');

INSERT INTO resource_master (
    resource_code, resource_name, description, route_path, display_order,
    show_in_menu, is_active
)
SELECT 'DASHBOARD', 'Dashboard', 'PMS workspace overview.', '/overview', 0, TRUE, TRUE
WHERE NOT EXISTS (
    SELECT 1 FROM resource_master WHERE resource_code = 'DASHBOARD'
);

INSERT INTO resource_master (
    resource_code, resource_name, description, route_path, display_order,
    show_in_menu, is_active
)
SELECT 'NOTIFICATIONS', 'Notifications', 'Personal in-app notifications.', '/notifications', 80, TRUE, TRUE
WHERE NOT EXISTS (
    SELECT 1 FROM resource_master WHERE resource_code = 'NOTIFICATIONS'
);

INSERT INTO role_resource_permission (role_id, resource_id, permission_id, is_active)
SELECT r.role_id, res.resource_id, p.permission_id, TRUE
FROM role_master r
JOIN resource_master res ON res.resource_code = 'DASHBOARD'
JOIN permission_master p ON p.permission_code = 'VIEW' AND p.is_active = TRUE
WHERE r.role_code IN ('HR_ADMIN', 'EMPLOYEE')
  AND r.is_active = TRUE
  AND NOT EXISTS (
      SELECT 1
      FROM role_resource_permission existing
      WHERE existing.role_id = r.role_id
        AND existing.resource_id = res.resource_id
        AND existing.permission_id = p.permission_id
  );

INSERT INTO role_resource_permission (role_id, resource_id, permission_id, is_active)
SELECT r.role_id, res.resource_id, p.permission_id, TRUE
FROM role_master r
JOIN resource_master res ON res.resource_code = 'NOTIFICATIONS'
JOIN permission_master p ON p.permission_code IN ('VIEW', 'EDIT') AND p.is_active = TRUE
WHERE r.role_code IN ('HR_ADMIN', 'EMPLOYEE')
  AND r.is_active = TRUE
  AND NOT EXISTS (
      SELECT 1
      FROM role_resource_permission existing
      WHERE existing.role_id = r.role_id
        AND existing.resource_id = res.resource_id
        AND existing.permission_id = p.permission_id
  );
