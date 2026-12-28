ALTER TABLE app_user
    ADD COLUMN must_change_password BOOLEAN NOT NULL DEFAULT FALSE;

INSERT INTO resource_master (
    resource_code, resource_name, description, route_path, display_order, show_in_menu, is_active
)
SELECT 'USER_ADMIN', 'User Administration', 'Manage user accounts and role assignments.',
       '/user-admin', 90, TRUE, TRUE
WHERE NOT EXISTS (
    SELECT 1 FROM resource_master WHERE resource_code = 'USER_ADMIN'
);

INSERT INTO role_resource_permission (role_id, resource_id, permission_id, is_active)
SELECT r.role_id, res.resource_id, p.permission_id, TRUE
FROM role_master r
JOIN resource_master res ON res.resource_code = 'USER_ADMIN'
JOIN permission_master p ON p.permission_code IN ('VIEW', 'CREATE', 'EDIT')
WHERE r.role_code = 'HR_ADMIN'
  AND NOT EXISTS (
      SELECT 1
      FROM role_resource_permission existing
      WHERE existing.role_id = r.role_id
        AND existing.resource_id = res.resource_id
        AND existing.permission_id = p.permission_id
  );
