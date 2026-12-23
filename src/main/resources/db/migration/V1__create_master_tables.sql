
-- =========================================
-- V1: MASTER TABLES
-- department, designation, employee, app_user
-- Requires MySQL 8.0.16+
-- =========================================


-- =========================================
-- 1. DEPARTMENT
-- =========================================

CREATE TABLE department (
                            department_id BIGINT AUTO_INCREMENT PRIMARY KEY,

                            department_code VARCHAR(20) NOT NULL,
                            department_name VARCHAR(100) NOT NULL,
                            description VARCHAR(500),

                            is_active BOOLEAN NOT NULL DEFAULT TRUE,

                            created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
                            created_by BIGINT,
                            modified_at DATETIME(6),
                            modified_by BIGINT,

                            CONSTRAINT uk_department_code
                                UNIQUE (department_code),

                            CONSTRAINT uk_department_name
                                UNIQUE (department_name)
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_unicode_ci;


-- =========================================
-- 2. DESIGNATION
-- Every designation belongs to exactly one department.
-- =========================================

CREATE TABLE designation (
                             designation_id BIGINT AUTO_INCREMENT PRIMARY KEY,

                             designation_code VARCHAR(30) NOT NULL,
                             designation_name VARCHAR(100) NOT NULL,
                             description VARCHAR(500),

                             department_id BIGINT NOT NULL,

                             is_active BOOLEAN NOT NULL DEFAULT TRUE,

                             created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
                             created_by BIGINT,
                             modified_at DATETIME(6),
                             modified_by BIGINT,

                             CONSTRAINT uk_designation_code
                                 UNIQUE (designation_code),

                             CONSTRAINT uk_designation_dept_name
                                 UNIQUE (department_id, designation_name),

    -- Supports the composite employee foreign key.
                             CONSTRAINT uk_designation_id_department
                                 UNIQUE (designation_id, department_id),

                             CONSTRAINT fk_designation_department
                                 FOREIGN KEY (department_id)
                                     REFERENCES department (department_id)
                                     ON DELETE RESTRICT
                                     ON UPDATE RESTRICT
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_unicode_ci;


-- =========================================
-- 3. EMPLOYEE
-- manager_id   = reporting manager / default L2
-- tech_lead_id = technical lead / default L1
--
-- Distinct reviewer validation happens at cycle launch.
-- =========================================

CREATE TABLE employee (
                          employee_id BIGINT AUTO_INCREMENT PRIMARY KEY,

                          employee_code VARCHAR(30) NOT NULL,
                          first_name VARCHAR(100) NOT NULL,
                          last_name VARCHAR(100) NOT NULL,

                          email VARCHAR(255) NOT NULL,
                          phone VARCHAR(20),

                          department_id BIGINT NOT NULL,
                          designation_id BIGINT NOT NULL,

                          manager_id BIGINT,
                          tech_lead_id BIGINT,

                          date_of_joining DATE NOT NULL,

                          employment_status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',

                          created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
                          created_by BIGINT,
                          modified_at DATETIME(6),
                          modified_by BIGINT,

                          CONSTRAINT uk_employee_code
                              UNIQUE (employee_code),

                          CONSTRAINT uk_employee_email
                              UNIQUE (email),

                          CONSTRAINT chk_employee_status
                              CHECK (employment_status IN ('ACTIVE', 'INACTIVE')),

                          CONSTRAINT fk_employee_department
                              FOREIGN KEY (department_id)
                                  REFERENCES department (department_id)
                                  ON DELETE RESTRICT
                                  ON UPDATE RESTRICT,

    -- Ensures designation belongs to the employee's department.
                          CONSTRAINT fk_employee_designation_department
                              FOREIGN KEY (designation_id, department_id)
                                  REFERENCES designation (designation_id, department_id)
                                  ON DELETE RESTRICT
                                  ON UPDATE RESTRICT,

                          CONSTRAINT fk_employee_manager
                              FOREIGN KEY (manager_id)
                                  REFERENCES employee (employee_id)
                                  ON DELETE RESTRICT
                                  ON UPDATE RESTRICT,

                          CONSTRAINT fk_employee_tech_lead
                              FOREIGN KEY (tech_lead_id)
                                  REFERENCES employee (employee_id)
                                  ON DELETE RESTRICT
                                  ON UPDATE RESTRICT
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_employee_department_designation
    ON employee (department_id, designation_id);

CREATE INDEX idx_employee_status
    ON employee (employment_status);

CREATE INDEX idx_employee_manager
    ON employee (manager_id);

CREATE INDEX idx_employee_tech_lead
    ON employee (tech_lead_id);


-- =========================================
-- 4. APP USER
-- HUMAN accounts belong to employees.
-- SYSTEM accounts have no employee and cannot log in.
--
-- Roles and permissions are managed separately through RBAC.
-- =========================================

CREATE TABLE app_user (
                          user_id BIGINT AUTO_INCREMENT PRIMARY KEY,

                          username VARCHAR(100) NOT NULL,
                          password_hash VARCHAR(255) NOT NULL,

                          account_type VARCHAR(20) NOT NULL,

                          employee_id BIGINT,

                          is_enabled BOOLEAN NOT NULL DEFAULT TRUE,

                          created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
                          created_by BIGINT,
                          modified_at DATETIME(6),
                          modified_by BIGINT,

                          CONSTRAINT uk_app_user_username
                              UNIQUE (username),

                          CONSTRAINT uk_app_user_employee
                              UNIQUE (employee_id),

                          CONSTRAINT chk_app_user_account_type
                              CHECK (account_type IN ('HUMAN', 'SYSTEM')),

                          CONSTRAINT chk_app_user_employee_link
                              CHECK (
                                  (account_type = 'HUMAN' AND employee_id IS NOT NULL)
                                      OR
                                  (account_type = 'SYSTEM' AND employee_id IS NULL)
                                  ),

                          CONSTRAINT chk_app_user_system_disabled
                              CHECK (
                                  account_type = 'HUMAN'
                                      OR is_enabled = FALSE
                                  ),

                          CONSTRAINT fk_app_user_employee
                              FOREIGN KEY (employee_id)
                                  REFERENCES employee (employee_id)
                                  ON DELETE RESTRICT
                                  ON UPDATE RESTRICT
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_unicode_ci;
-- =========================================
-- 5. SYSTEM ACCOUNT
-- Used for system-generated audit records.
-- SYSTEM accounts cannot log in.
-- =========================================

