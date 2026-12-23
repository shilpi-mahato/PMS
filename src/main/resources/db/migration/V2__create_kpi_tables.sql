
-- =========================================
-- V2: KPI MANAGEMENT TABLES
-- kpi_category, kpi, designation_category, designation_kpi
--
-- Database-enforced rules:
--   * A category belongs to one department.
--   * A KPI belongs to one category.
--   * A designation can map only to categories in its department.
--   * A designation KPI must belong to its mapped category.
--   * Codes and names are unique within their parent.
--
-- Service-enforced rules:
--   * Category weightages total exactly 100 per designation.
--   * Every mapped category has at least one KPI.
--   * Inactive categories and KPIs cannot be newly mapped.
-- =========================================


-- =========================================
-- 1. KPI CATEGORY
-- =========================================

CREATE TABLE kpi_category (
                              category_id BIGINT AUTO_INCREMENT PRIMARY KEY,

                              department_id BIGINT NOT NULL,

                              category_code VARCHAR(30) NOT NULL,
                              category_name VARCHAR(100) NOT NULL,
                              description VARCHAR(500),

                              is_active BOOLEAN NOT NULL DEFAULT TRUE,

                              created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
                              created_by BIGINT,
                              modified_at DATETIME(6),
                              modified_by BIGINT,

                              CONSTRAINT uk_kpi_category_code
                                  UNIQUE (department_id, category_code),

                              CONSTRAINT uk_kpi_category_name
                                  UNIQUE (department_id, category_name),

    -- Required for composite foreign keys.
                              CONSTRAINT uk_kpi_category_id_department
                                  UNIQUE (category_id, department_id),

                              CONSTRAINT fk_kpi_category_department
                                  FOREIGN KEY (department_id)
                                      REFERENCES department (department_id)
                                      ON DELETE RESTRICT
                                      ON UPDATE RESTRICT
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_unicode_ci;


-- =========================================
-- 2. KPI
-- Each KPI belongs to exactly one category.
-- =========================================

CREATE TABLE kpi (
                     kpi_id BIGINT AUTO_INCREMENT PRIMARY KEY,

                     category_id BIGINT NOT NULL,

                     kpi_code VARCHAR(30) NOT NULL,
                     kpi_name VARCHAR(150) NOT NULL,
                     description VARCHAR(1000),

                     is_active BOOLEAN NOT NULL DEFAULT TRUE,

                     created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
                     created_by BIGINT,
                     modified_at DATETIME(6),
                     modified_by BIGINT,

                     CONSTRAINT uk_kpi_code
                         UNIQUE (category_id, kpi_code),

                     CONSTRAINT uk_kpi_name
                         UNIQUE (category_id, kpi_name),

    -- Required for composite foreign keys.
                     CONSTRAINT uk_kpi_id_category
                         UNIQUE (kpi_id, category_id),

                     CONSTRAINT fk_kpi_category
                         FOREIGN KEY (category_id)
                             REFERENCES kpi_category (category_id)
                             ON DELETE RESTRICT
                             ON UPDATE RESTRICT
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_unicode_ci;


-- =========================================
-- 3. DESIGNATION CATEGORY
-- Stores category weightage for each designation.
-- department_id exists to enforce department consistency.
-- =========================================

CREATE TABLE designation_category (
                                      designation_category_id BIGINT AUTO_INCREMENT PRIMARY KEY,

                                      designation_id BIGINT NOT NULL,
                                      department_id BIGINT NOT NULL,
                                      category_id BIGINT NOT NULL,

                                      weightage DECIMAL(5,2) NOT NULL,

                                      is_active BOOLEAN NOT NULL DEFAULT TRUE,

                                      created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
                                      created_by BIGINT,
                                      modified_at DATETIME(6),
                                      modified_by BIGINT,

                                      CONSTRAINT uk_designation_category
                                          UNIQUE (designation_id, category_id),

    -- Required for designation_kpi composite foreign key.
                                      CONSTRAINT uk_designation_category_id_category
                                          UNIQUE (designation_category_id, category_id),

                                      CONSTRAINT chk_designation_category_weightage
                                          CHECK (weightage > 0 AND weightage <= 100),

                                      CONSTRAINT fk_designation_category_designation
                                          FOREIGN KEY (designation_id, department_id)
                                              REFERENCES designation (designation_id, department_id)
                                              ON DELETE RESTRICT
                                              ON UPDATE RESTRICT,

                                      CONSTRAINT fk_designation_category_category
                                          FOREIGN KEY (category_id, department_id)
                                              REFERENCES kpi_category (category_id, department_id)
                                              ON DELETE RESTRICT
                                              ON UPDATE RESTRICT
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_unicode_ci;


-- =========================================
-- 4. DESIGNATION KPI
-- Maps KPIs under a designation's mapped category.
-- Category weightage is stored only in designation_category.
-- =========================================

CREATE TABLE designation_kpi (
                                 designation_kpi_id BIGINT AUTO_INCREMENT PRIMARY KEY,

                                 designation_category_id BIGINT NOT NULL,
                                 category_id BIGINT NOT NULL,
                                 kpi_id BIGINT NOT NULL,

                                 target_description VARCHAR(500),

                                 is_active BOOLEAN NOT NULL DEFAULT TRUE,

                                 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
                                 created_by BIGINT,
                                 modified_at DATETIME(6),
                                 modified_by BIGINT,

                                 CONSTRAINT uk_designation_kpi
                                     UNIQUE (designation_category_id, kpi_id),

                                 CONSTRAINT fk_designation_kpi_designation_category
                                     FOREIGN KEY (designation_category_id, category_id)
                                         REFERENCES designation_category (designation_category_id, category_id)
                                         ON DELETE RESTRICT
                                         ON UPDATE RESTRICT,

                                 CONSTRAINT fk_designation_kpi_kpi
                                     FOREIGN KEY (kpi_id, category_id)
                                         REFERENCES kpi (kpi_id, category_id)
                                         ON DELETE RESTRICT
                                         ON UPDATE RESTRICT
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_unicode_ci;


-- =========================================
-- 5. INDEXES
-- Explicit indexes for foreign-key lookups.
-- =========================================

CREATE INDEX idx_kpi_category_active
    ON kpi_category (department_id, is_active);

CREATE INDEX idx_kpi_active
    ON kpi (category_id, is_active);

CREATE INDEX idx_designation_category_designation
    ON designation_category (designation_id, department_id);

CREATE INDEX idx_designation_category_category
    ON designation_category (category_id, department_id);

CREATE INDEX idx_designation_kpi_category
    ON designation_kpi (designation_category_id, category_id);

CREATE INDEX idx_designation_kpi_kpi
    ON designation_kpi (kpi_id, category_id);
