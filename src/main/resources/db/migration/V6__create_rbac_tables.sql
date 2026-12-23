
-- =========================================
-- V6: ROLE-BASED ACCESS CONTROL (RBAC)
--
-- Tables:
--   1. role_master
--   2. resource_master
--   3. permission_master
--   4. role_resource_permission
--   5. employee_role_mapping
--
-- Also:
--   * app_user has no role column.
--   * vw_employee_permission provides effective
--     permissions for each employee.
--
-- Data-level authorization remains in the service layer.
-- =========================================


-- =========================================
-- 1. ROLE MASTER
-- =========================================

CREATE TABLE role_master (
                             role_id BIGINT NOT NULL AUTO_INCREMENT,

                             role_code VARCHAR(30) NOT NULL,
                             role_name VARCHAR(100) NOT NULL,
                             description VARCHAR(500),

                             is_system_role BOOLEAN NOT NULL DEFAULT FALSE,
                             is_active BOOLEAN NOT NULL DEFAULT TRUE,

                             created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
                             created_by BIGINT,

                             modified_at DATETIME(6),
                             modified_by BIGINT,

                             PRIMARY KEY (role_id),

                             CONSTRAINT uk_role_master_code
                                 UNIQUE (role_code),

                             CONSTRAINT uk_role_master_name
                                 UNIQUE (role_name),

                             CONSTRAINT chk_role_master_code
                                 CHECK (CHAR_LENGTH(TRIM(role_code)) > 0),

                             CONSTRAINT chk_role_master_name
                                 CHECK (CHAR_LENGTH(TRIM(role_name)) > 0),

                             CONSTRAINT fk_role_master_created_by
                                 FOREIGN KEY (created_by)
                                     REFERENCES app_user (user_id)
                                     ON DELETE RESTRICT
                                     ON UPDATE RESTRICT,

                             CONSTRAINT fk_role_master_modified_by
                                 FOREIGN KEY (modified_by)
                                     REFERENCES app_user (user_id)
                                     ON DELETE RESTRICT
                                     ON UPDATE RESTRICT

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_unicode_ci;


-- =========================================
-- 2. RESOURCE MASTER
-- Represents application screens/resources.
-- =========================================

CREATE TABLE resource_master (
                                 resource_id BIGINT NOT NULL AUTO_INCREMENT,

                                 resource_code VARCHAR(50) NOT NULL,
                                 resource_name VARCHAR(100) NOT NULL,
                                 description VARCHAR(500),

                                 route_path VARCHAR(200),
                                 display_order INT NOT NULL DEFAULT 0,
                                 show_in_menu BOOLEAN NOT NULL DEFAULT TRUE,

                                 is_active BOOLEAN NOT NULL DEFAULT TRUE,

                                 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
                                 created_by BIGINT,

                                 modified_at DATETIME(6),
                                 modified_by BIGINT,

                                 PRIMARY KEY (resource_id),

                                 CONSTRAINT uk_resource_master_code
                                     UNIQUE (resource_code),

                                 CONSTRAINT uk_resource_master_name
                                     UNIQUE (resource_name),

                                 CONSTRAINT uk_resource_master_route
                                     UNIQUE (route_path),

                                 CONSTRAINT chk_resource_master_code
                                     CHECK (CHAR_LENGTH(TRIM(resource_code)) > 0),

                                 CONSTRAINT chk_resource_master_name
                                     CHECK (CHAR_LENGTH(TRIM(resource_name)) > 0),

                                 CONSTRAINT chk_resource_master_display_order
                                     CHECK (display_order >= 0),

                                 CONSTRAINT fk_resource_master_created_by
                                     FOREIGN KEY (created_by)
                                         REFERENCES app_user (user_id)
                                         ON DELETE RESTRICT
                                         ON UPDATE RESTRICT,

                                 CONSTRAINT fk_resource_master_modified_by
                                     FOREIGN KEY (modified_by)
                                         REFERENCES app_user (user_id)
                                         ON DELETE RESTRICT
                                         ON UPDATE RESTRICT

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_unicode_ci;


-- =========================================
-- 3. PERMISSION MASTER
-- Represents actions allowed on resources.
-- =========================================

CREATE TABLE permission_master (
                                   permission_id BIGINT NOT NULL AUTO_INCREMENT,

                                   permission_code VARCHAR(30) NOT NULL,
                                   permission_name VARCHAR(100) NOT NULL,
                                   description VARCHAR(500),

                                   is_active BOOLEAN NOT NULL DEFAULT TRUE,

                                   created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
                                   created_by BIGINT,

                                   modified_at DATETIME(6),
                                   modified_by BIGINT,

                                   PRIMARY KEY (permission_id),

                                   CONSTRAINT uk_permission_master_code
                                       UNIQUE (permission_code),

                                   CONSTRAINT uk_permission_master_name
                                       UNIQUE (permission_name),

                                   CONSTRAINT chk_permission_master_code
                                       CHECK (CHAR_LENGTH(TRIM(permission_code)) > 0),

                                   CONSTRAINT chk_permission_master_name
                                       CHECK (CHAR_LENGTH(TRIM(permission_name)) > 0),

                                   CONSTRAINT fk_permission_master_created_by
                                       FOREIGN KEY (created_by)
                                           REFERENCES app_user (user_id)
                                           ON DELETE RESTRICT
                                           ON UPDATE RESTRICT,

                                   CONSTRAINT fk_permission_master_modified_by
                                       FOREIGN KEY (modified_by)
                                           REFERENCES app_user (user_id)
                                           ON DELETE RESTRICT
                                           ON UPDATE RESTRICT

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_unicode_ci;


-- =========================================
-- 4. ROLE RESOURCE PERMISSION
-- =========================================

CREATE TABLE role_resource_permission (
                                          role_resource_permission_id BIGINT NOT NULL AUTO_INCREMENT,

                                          role_id BIGINT NOT NULL,
                                          resource_id BIGINT NOT NULL,
                                          permission_id BIGINT NOT NULL,

                                          is_active BOOLEAN NOT NULL DEFAULT TRUE,

                                          created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
                                          created_by BIGINT,

                                          modified_at DATETIME(6),
                                          modified_by BIGINT,

                                          PRIMARY KEY (role_resource_permission_id),

                                          CONSTRAINT uk_role_resource_permission
                                              UNIQUE (role_id, resource_id, permission_id),

                                          CONSTRAINT fk_rrp_role
                                              FOREIGN KEY (role_id)
                                                  REFERENCES role_master (role_id)
                                                  ON DELETE RESTRICT
                                                  ON UPDATE RESTRICT,

                                          CONSTRAINT fk_rrp_resource
                                              FOREIGN KEY (resource_id)
                                                  REFERENCES resource_master (resource_id)
                                                  ON DELETE RESTRICT
                                                  ON UPDATE RESTRICT,

                                          CONSTRAINT fk_rrp_permission
                                              FOREIGN KEY (permission_id)
                                                  REFERENCES permission_master (permission_id)
                                                  ON DELETE RESTRICT
                                                  ON UPDATE RESTRICT,

                                          CONSTRAINT fk_rrp_created_by
                                              FOREIGN KEY (created_by)
                                                  REFERENCES app_user (user_id)
                                                  ON DELETE RESTRICT
                                                  ON UPDATE RESTRICT,

                                          CONSTRAINT fk_rrp_modified_by
                                              FOREIGN KEY (modified_by)
                                                  REFERENCES app_user (user_id)
                                                  ON DELETE RESTRICT
                                                  ON UPDATE RESTRICT

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_unicode_ci;


-- =========================================
-- 5. EMPLOYEE ROLE MAPPING
-- =========================================

CREATE TABLE employee_role_mapping (
                                       employee_role_id BIGINT NOT NULL AUTO_INCREMENT,

                                       employee_id BIGINT NOT NULL,
                                       role_id BIGINT NOT NULL,

                                       is_active BOOLEAN NOT NULL DEFAULT TRUE,

                                       created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
                                       created_by BIGINT,

                                       modified_at DATETIME(6),
                                       modified_by BIGINT,

                                       PRIMARY KEY (employee_role_id),

                                       CONSTRAINT uk_employee_role_mapping
                                           UNIQUE (employee_id, role_id),

                                       CONSTRAINT fk_employee_role_mapping_employee
                                           FOREIGN KEY (employee_id)
                                               REFERENCES employee (employee_id)
                                               ON DELETE RESTRICT
                                               ON UPDATE RESTRICT,

                                       CONSTRAINT fk_employee_role_mapping_role
                                           FOREIGN KEY (role_id)
                                               REFERENCES role_master (role_id)
                                               ON DELETE RESTRICT
                                               ON UPDATE RESTRICT,

                                       CONSTRAINT fk_employee_role_mapping_created_by
                                           FOREIGN KEY (created_by)
                                               REFERENCES app_user (user_id)
                                               ON DELETE RESTRICT
                                               ON UPDATE RESTRICT,

                                       CONSTRAINT fk_employee_role_mapping_modified_by
                                           FOREIGN KEY (modified_by)
                                               REFERENCES app_user (user_id)
                                               ON DELETE RESTRICT
                                               ON UPDATE RESTRICT

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_unicode_ci;


-- =========================================
-- 6. INDEXES
-- =========================================

CREATE INDEX idx_employee_role_mapping_role
    ON employee_role_mapping (role_id);

CREATE INDEX idx_rrp_resource
    ON role_resource_permission (resource_id);

CREATE INDEX idx_rrp_permission
    ON role_resource_permission (permission_id);


-- =========================================
-- 7. EMPLOYEE PERMISSION VIEW
-- =========================================

CREATE OR REPLACE VIEW vw_employee_permission AS

SELECT DISTINCT
    erm.employee_id,
    rm.role_code,
    res.resource_code,
    pm.permission_code,

    CONCAT(
            res.resource_code,
            ':',
            pm.permission_code
    ) AS authority

FROM employee_role_mapping erm

         JOIN role_master rm
              ON rm.role_id = erm.role_id
                  AND rm.is_active = TRUE

         JOIN role_resource_permission rrp
              ON rrp.role_id = rm.role_id
                  AND rrp.is_active = TRUE

         JOIN resource_master res
              ON res.resource_id = rrp.resource_id
                  AND res.is_active = TRUE

         JOIN permission_master pm
              ON pm.permission_id = rrp.permission_id
                  AND pm.is_active = TRUE

WHERE erm.is_active = TRUE;
