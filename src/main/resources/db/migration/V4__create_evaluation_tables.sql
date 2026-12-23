
-- =========================================
-- V4: EMPLOYEE CYCLE AND EVALUATION MANAGEMENT
--
-- Tables:
--   1. employee_cycle
--   2. employee_cycle_kpi
--   3. kpi_request
--   4. evaluation
--   5. evaluation_kpi
--
-- Database-enforced rules:
--   * One employee_cycle per employee per cycle.
--   * Valid progress and evaluation statuses.
--   * Final rating and release timestamps match progress status.
--   * Employee, L1 and L2 are three different people.
--   * A KPI appears only once in an employee's cycle snapshot.
--   * An evaluation rates only KPIs of the SAME employee_cycle.
--   * Ratings are whole numbers from 1 to 5.
--   * One SELF, L1 and L2 evaluation per employee_cycle.
--   * Only ONE pending or approved extra KPI request per employee_cycle.
--
-- Service-enforced rules:
--   * Role and reviewer assignment authorization.
--   * Stage order and evaluation ownership.
--   * All KPIs rated and comments >= 10 characters before submission.
--   * Score calculation and final rating updates.
--   * Extra KPI eligibility and snapshot creation.
-- =========================================


-- =========================================
-- 1. EMPLOYEE CYCLE
--
-- One record per employee per performance cycle.
-- Department, designation and reviewers are snapshots
-- taken at cycle launch.
--
-- progress_status:
--   NOT_STARTED -> SELF_SUBMITTED -> L1_SUBMITTED
--   -> L2_SUBMITTED -> RELEASED
--
-- Removed employees retain their progress status.
-- =========================================

CREATE TABLE employee_cycle (
                                employee_cycle_id BIGINT AUTO_INCREMENT PRIMARY KEY,

                                cycle_id BIGINT NOT NULL,
                                employee_id BIGINT NOT NULL,

                                department_id BIGINT NOT NULL,
                                designation_id BIGINT NOT NULL,

                                l1_reviewer_id BIGINT NOT NULL,
                                l2_reviewer_id BIGINT NOT NULL,

                                progress_status VARCHAR(20) NOT NULL DEFAULT 'NOT_STARTED',

                                final_rating DECIMAL(4,2),
                                released_at DATETIME(6),

                                removed_at DATETIME(6),
                                removed_by BIGINT,
                                removal_reason VARCHAR(500),

                                version BIGINT NOT NULL DEFAULT 0,

                                created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
                                created_by BIGINT,
                                modified_at DATETIME(6),
                                modified_by BIGINT,

                                CONSTRAINT uk_employee_cycle
                                    UNIQUE (cycle_id, employee_id),

                                CONSTRAINT chk_employee_cycle_status
                                    CHECK (
                                        progress_status IN (
                                                            'NOT_STARTED',
                                                            'SELF_SUBMITTED',
                                                            'L1_SUBMITTED',
                                                            'L2_SUBMITTED',
                                                            'RELEASED'
                                            )
                                        ),

                                CONSTRAINT chk_employee_cycle_reviewers
                                    CHECK (
                                        employee_id <> l1_reviewer_id
                                            AND employee_id <> l2_reviewer_id
                                            AND l1_reviewer_id <> l2_reviewer_id
                                        ),

                                CONSTRAINT chk_employee_cycle_final_rating
                                    CHECK (
                                        (
                                            progress_status IN ('L2_SUBMITTED', 'RELEASED')
                                                AND final_rating IS NOT NULL
                                                AND final_rating >= 1
                                                AND final_rating <= 5
                                            )
                                            OR
                                        (
                                            progress_status IN (
                                                                'NOT_STARTED',
                                                                'SELF_SUBMITTED',
                                                                'L1_SUBMITTED'
                                                )
                                                AND final_rating IS NULL
                                            )
                                        ),

                                CONSTRAINT chk_employee_cycle_released
                                    CHECK (
                                        (
                                            progress_status = 'RELEASED'
                                                AND released_at IS NOT NULL
                                            )
                                            OR
                                        (
                                            progress_status <> 'RELEASED'
                                                AND released_at IS NULL
                                            )
                                        ),

                                CONSTRAINT chk_employee_cycle_removal
                                    CHECK (
                                        (
                                            removed_at IS NULL
                                                AND removed_by IS NULL
                                                AND removal_reason IS NULL
                                            )
                                            OR
                                        (
                                            removed_at IS NOT NULL
                                                AND removed_by IS NOT NULL
                                                AND removal_reason IS NOT NULL
                                                AND CHAR_LENGTH(TRIM(removal_reason)) > 0
                                            )
                                        ),

                                CONSTRAINT chk_employee_cycle_version
                                    CHECK (version >= 0),

                                CONSTRAINT fk_employee_cycle_cycle
                                    FOREIGN KEY (cycle_id)
                                        REFERENCES performance_cycle (cycle_id)
                                        ON DELETE RESTRICT
                                        ON UPDATE RESTRICT,

                                CONSTRAINT fk_employee_cycle_employee
                                    FOREIGN KEY (employee_id)
                                        REFERENCES employee (employee_id)
                                        ON DELETE RESTRICT
                                        ON UPDATE RESTRICT,

                                CONSTRAINT fk_employee_cycle_department
                                    FOREIGN KEY (department_id)
                                        REFERENCES department (department_id)
                                        ON DELETE RESTRICT
                                        ON UPDATE RESTRICT,

                                CONSTRAINT fk_employee_cycle_designation
                                    FOREIGN KEY (designation_id, department_id)
                                        REFERENCES designation (designation_id, department_id)
                                        ON DELETE RESTRICT
                                        ON UPDATE RESTRICT,

                                CONSTRAINT fk_employee_cycle_l1
                                    FOREIGN KEY (l1_reviewer_id)
                                        REFERENCES employee (employee_id)
                                        ON DELETE RESTRICT
                                        ON UPDATE RESTRICT,

                                CONSTRAINT fk_employee_cycle_l2
                                    FOREIGN KEY (l2_reviewer_id)
                                        REFERENCES employee (employee_id)
                                        ON DELETE RESTRICT
                                        ON UPDATE RESTRICT,

                                CONSTRAINT fk_employee_cycle_removed_by
                                    FOREIGN KEY (removed_by)
                                        REFERENCES app_user (user_id)
                                        ON DELETE RESTRICT
                                        ON UPDATE RESTRICT
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_unicode_ci;


-- =========================================
-- 2. EMPLOYEE CYCLE KPI
--
-- Snapshot of assigned KPIs at cycle launch.
-- Approved additional KPIs create additional snapshot rows.
--
-- Names, descriptions and category weightage are copied
-- so future library changes do not alter historical cycles.
--
-- Insert-only snapshot.
-- =========================================

CREATE TABLE employee_cycle_kpi (
                                    employee_cycle_kpi_id BIGINT AUTO_INCREMENT PRIMARY KEY,

                                    employee_cycle_id BIGINT NOT NULL,

                                    category_id BIGINT NOT NULL,
                                    kpi_id BIGINT NOT NULL,

                                    category_name_snapshot VARCHAR(100) NOT NULL,
                                    kpi_name_snapshot VARCHAR(150) NOT NULL,
                                    kpi_description_snapshot VARCHAR(1000),
                                    target_description_snapshot VARCHAR(500),

                                    category_weightage_snapshot DECIMAL(5,2) NOT NULL,

                                    source_type VARCHAR(20) NOT NULL DEFAULT 'STANDARD',
                                    display_order INT NOT NULL DEFAULT 0,

                                    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
                                    created_by BIGINT,

                                    CONSTRAINT uk_employee_cycle_kpi
                                        UNIQUE (employee_cycle_id, kpi_id),

                                    CONSTRAINT uk_employee_cycle_kpi_reference
                                        UNIQUE (employee_cycle_kpi_id, employee_cycle_id),

                                    CONSTRAINT chk_employee_cycle_kpi_weightage
                                        CHECK (
                                            category_weightage_snapshot > 0
                                                AND category_weightage_snapshot <= 100
                                            ),

                                    CONSTRAINT chk_employee_cycle_kpi_source
                                        CHECK (source_type IN ('STANDARD', 'ADDITIONAL')),

                                    CONSTRAINT chk_employee_cycle_kpi_display_order
                                        CHECK (display_order >= 0),

                                    CONSTRAINT fk_employee_cycle_kpi_employee_cycle
                                        FOREIGN KEY (employee_cycle_id)
                                            REFERENCES employee_cycle (employee_cycle_id)
                                            ON DELETE RESTRICT
                                            ON UPDATE RESTRICT,

                                    CONSTRAINT fk_employee_cycle_kpi_kpi
                                        FOREIGN KEY (kpi_id, category_id)
                                            REFERENCES kpi (kpi_id, category_id)
                                            ON DELETE RESTRICT
                                            ON UPDATE RESTRICT
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_unicode_ci;


-- =========================================
-- 3. KPI REQUEST
--
-- One pending or approved request per employee_cycle.
-- Rejected or expired requests allow a new request.
--
-- Approved requests must create an employee_cycle_kpi
-- snapshot in the same service transaction.
-- =========================================

CREATE TABLE kpi_request (
                             kpi_request_id BIGINT AUTO_INCREMENT PRIMARY KEY,

                             employee_cycle_id BIGINT NOT NULL,
                             kpi_id BIGINT NOT NULL,

                             reason VARCHAR(1000) NOT NULL,

                             status VARCHAR(20) NOT NULL DEFAULT 'PENDING',

                             requested_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),

                             reviewed_by BIGINT,
                             reviewed_at DATETIME(6),
                             review_comment VARCHAR(1000),

    -- Allows only one PENDING or APPROVED request
    -- per employee_cycle.
                             active_request_marker TINYINT
                                 GENERATED ALWAYS AS (
                                     CASE
                                         WHEN status IN ('PENDING', 'APPROVED') THEN 1
                                         ELSE NULL
                                         END
                                     ) STORED,

                             created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
                             created_by BIGINT,
                             modified_at DATETIME(6),
                             modified_by BIGINT,

                             CONSTRAINT uk_kpi_request_active
                                 UNIQUE (employee_cycle_id, active_request_marker),

                             CONSTRAINT chk_kpi_request_status
                                 CHECK (
                                     status IN ('PENDING', 'APPROVED', 'REJECTED', 'EXPIRED')
                                     ),

                             CONSTRAINT chk_kpi_request_reason
                                 CHECK (CHAR_LENGTH(TRIM(reason)) > 0),

                             CONSTRAINT chk_kpi_request_review
                                 CHECK (
                                     (
                                         status IN ('PENDING', 'EXPIRED')
                                             AND reviewed_by IS NULL
                                             AND reviewed_at IS NULL
                                             AND review_comment IS NULL
                                         )
                                         OR
                                     (
                                         status IN ('APPROVED', 'REJECTED')
                                             AND reviewed_by IS NOT NULL
                                             AND reviewed_at IS NOT NULL
                                             AND review_comment IS NOT NULL
                                             AND CHAR_LENGTH(TRIM(review_comment)) > 0
                                         )
                                     ),

                             CONSTRAINT fk_kpi_request_employee_cycle
                                 FOREIGN KEY (employee_cycle_id)
                                     REFERENCES employee_cycle (employee_cycle_id)
                                     ON DELETE RESTRICT
                                     ON UPDATE RESTRICT,

                             CONSTRAINT fk_kpi_request_kpi
                                 FOREIGN KEY (kpi_id)
                                     REFERENCES kpi (kpi_id)
                                     ON DELETE RESTRICT
                                     ON UPDATE RESTRICT,

                             CONSTRAINT fk_kpi_request_reviewed_by
                                 FOREIGN KEY (reviewed_by)
                                     REFERENCES app_user (user_id)
                                     ON DELETE RESTRICT
                                     ON UPDATE RESTRICT
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_unicode_ci;


-- =========================================
-- 4. EVALUATION
--
-- One evaluation per employee_cycle per stage:
-- SELF, L1 and L2.
--
-- DRAFT: Saved but not submitted.
-- SUBMITTED: Submitted by author or auto-submitted.
-- MISSED: Deadline passed with incomplete ratings.
--
-- Reopened evaluations return to DRAFT.
-- =========================================

CREATE TABLE evaluation (
                            evaluation_id BIGINT AUTO_INCREMENT PRIMARY KEY,

                            employee_cycle_id BIGINT NOT NULL,
                            evaluator_employee_id BIGINT NOT NULL,

                            evaluation_type VARCHAR(20) NOT NULL,
                            status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',

                            overall_comments VARCHAR(2000),
                            overall_score DECIMAL(4,2),

                            submitted_at DATETIME(6),
                            auto_submitted BOOLEAN NOT NULL DEFAULT FALSE,
                            due_date_override DATE,

                            version BIGINT NOT NULL DEFAULT 0,

                            created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
                            created_by BIGINT,
                            modified_at DATETIME(6),
                            modified_by BIGINT,

                            CONSTRAINT uk_evaluation_stage
                                UNIQUE (employee_cycle_id, evaluation_type),

                            CONSTRAINT uk_evaluation_reference
                                UNIQUE (evaluation_id, employee_cycle_id),

                            CONSTRAINT chk_evaluation_type
                                CHECK (evaluation_type IN ('SELF', 'L1', 'L2')),

                            CONSTRAINT chk_evaluation_status
                                CHECK (status IN ('DRAFT', 'SUBMITTED', 'MISSED')),

                            CONSTRAINT chk_evaluation_score
                                CHECK (
                                    overall_score IS NULL
                                        OR (overall_score >= 1 AND overall_score <= 5)
                                    ),

                            CONSTRAINT chk_evaluation_submission
                                CHECK (
                                    (
                                        status = 'SUBMITTED'
                                            AND submitted_at IS NOT NULL
                                            AND overall_score IS NOT NULL
                                        )
                                        OR
                                    (
                                        status IN ('DRAFT', 'MISSED')
                                            AND submitted_at IS NULL
                                            AND overall_score IS NULL
                                            AND auto_submitted = FALSE
                                        )
                                    ),

                            CONSTRAINT chk_evaluation_version
                                CHECK (version >= 0),

                            CONSTRAINT fk_evaluation_employee_cycle
                                FOREIGN KEY (employee_cycle_id)
                                    REFERENCES employee_cycle (employee_cycle_id)
                                    ON DELETE RESTRICT
                                    ON UPDATE RESTRICT,

                            CONSTRAINT fk_evaluation_evaluator
                                FOREIGN KEY (evaluator_employee_id)
                                    REFERENCES employee (employee_id)
                                    ON DELETE RESTRICT
                                    ON UPDATE RESTRICT
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_unicode_ci;


-- =========================================
-- 5. EVALUATION KPI
--
-- One rating and comment per KPI per evaluation.
-- Rating/comment may be empty during DRAFT or MISSED.
--
-- employee_cycle_id is intentionally repeated.
-- Composite foreign keys guarantee that both the evaluation
-- and KPI snapshot belong to the same employee_cycle.
-- =========================================

CREATE TABLE evaluation_kpi (
                                evaluation_kpi_id BIGINT AUTO_INCREMENT PRIMARY KEY,

                                evaluation_id BIGINT NOT NULL,
                                employee_cycle_id BIGINT NOT NULL,
                                employee_cycle_kpi_id BIGINT NOT NULL,

                                rating TINYINT UNSIGNED,
                                comment VARCHAR(2000),

                                created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
                                created_by BIGINT,
                                modified_at DATETIME(6),
                                modified_by BIGINT,

                                CONSTRAINT uk_evaluation_kpi
                                    UNIQUE (evaluation_id, employee_cycle_kpi_id),

                                CONSTRAINT chk_evaluation_kpi_rating
                                    CHECK (rating IS NULL OR rating BETWEEN 1 AND 5),

                                CONSTRAINT fk_evaluation_kpi_evaluation
                                    FOREIGN KEY (evaluation_id, employee_cycle_id)
                                        REFERENCES evaluation (evaluation_id, employee_cycle_id)
                                        ON DELETE RESTRICT
                                        ON UPDATE RESTRICT,

                                CONSTRAINT fk_evaluation_kpi_employee_cycle_kpi
                                    FOREIGN KEY (employee_cycle_kpi_id, employee_cycle_id)
                                        REFERENCES employee_cycle_kpi (
                                                                       employee_cycle_kpi_id,
                                                                       employee_cycle_id
                                            )
                                        ON DELETE RESTRICT
                                        ON UPDATE RESTRICT
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_unicode_ci;


-- =========================================
-- 6. INDEXES
-- =========================================

CREATE INDEX idx_employee_cycle_employee
    ON employee_cycle (employee_id);

CREATE INDEX idx_employee_cycle_progress
    ON employee_cycle (cycle_id, progress_status);

CREATE INDEX idx_employee_cycle_l1
    ON employee_cycle (l1_reviewer_id, progress_status);

CREATE INDEX idx_employee_cycle_l2
    ON employee_cycle (l2_reviewer_id, progress_status);

CREATE INDEX idx_employee_cycle_kpi_category
    ON employee_cycle_kpi (employee_cycle_id, category_id);

CREATE INDEX idx_kpi_request_status
    ON kpi_request (employee_cycle_id, status);

CREATE INDEX idx_kpi_request_kpi
    ON kpi_request (kpi_id);

CREATE INDEX idx_evaluation_evaluator
    ON evaluation (evaluator_employee_id, status);

CREATE INDEX idx_evaluation_kpi_employee_cycle
    ON evaluation_kpi (employee_cycle_id);
