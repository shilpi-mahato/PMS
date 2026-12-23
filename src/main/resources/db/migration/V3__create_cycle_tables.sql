
-- =========================================
-- V3: PERFORMANCE CYCLE MANAGEMENT
-- Tables:
--   1. performance_cycle
--   2. cycle_reviewer_override
--   3. cycle_skipped_employee
--
-- Database-enforced rules:
--   * Review period start < review period end.
--   * Deadlines follow the required sequence.
--   * Lifecycle status and timestamps remain consistent.
--   * Employee, L1 and L2 reviewers are distinct in overrides.
--
-- Service-enforced rules:
--   * Deadlines are on or after the launch date.
--   * Active cycle review periods cannot overlap.
--   * Concurrent launches are serialized using a shared lock.
--   * Only DRAFT cycles can be launched.
--   * Default reviewers must be three distinct employees.
--   * Reviewer overrides cannot be changed after launch.
--   * released_at records the first release only.
-- =========================================


-- =========================================
-- 1. PERFORMANCE CYCLE
-- =========================================

CREATE TABLE performance_cycle (
                                   cycle_id BIGINT AUTO_INCREMENT PRIMARY KEY,

                                   cycle_code VARCHAR(30) NOT NULL,
                                   cycle_name VARCHAR(150) NOT NULL,
                                   description VARCHAR(1000),

                                   review_period_start DATE NOT NULL,
                                   review_period_end DATE NOT NULL,

                                   goal_setting_end DATE NOT NULL,
                                   self_review_end DATE NOT NULL,
                                   l1_review_end DATE NOT NULL,
                                   l2_review_end DATE NOT NULL,

                                   status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',

                                   launched_at DATETIME(6),
                                   released_at DATETIME(6),
                                   closed_at DATETIME(6),

                                   created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
                                   created_by BIGINT,
                                   modified_at DATETIME(6),
                                   modified_by BIGINT,

                                   CONSTRAINT uk_performance_cycle_code
                                       UNIQUE (cycle_code),

                                   CONSTRAINT chk_performance_cycle_status
                                       CHECK (status IN ('DRAFT', 'LAUNCHED', 'RELEASED', 'CLOSED')),

                                   CONSTRAINT chk_performance_cycle_period
                                       CHECK (review_period_start < review_period_end),

                                   CONSTRAINT chk_performance_cycle_deadline_order
                                       CHECK (
                                           goal_setting_end < self_review_end
                                               AND self_review_end < l1_review_end
                                               AND l1_review_end < l2_review_end
                                           ),

                                   CONSTRAINT chk_performance_cycle_timestamps
                                       CHECK (
                                           (
                                               status = 'DRAFT'
                                                   AND launched_at IS NULL
                                                   AND released_at IS NULL
                                                   AND closed_at IS NULL
                                               )
                                               OR
                                           (
                                               status = 'LAUNCHED'
                                                   AND launched_at IS NOT NULL
                                                   AND released_at IS NULL
                                                   AND closed_at IS NULL
                                               )
                                               OR
                                           (
                                               status = 'RELEASED'
                                                   AND launched_at IS NOT NULL
                                                   AND released_at IS NOT NULL
                                                   AND closed_at IS NULL
                                                   AND launched_at <= released_at
                                               )
                                               OR
                                           (
                                               status = 'CLOSED'
                                                   AND launched_at IS NOT NULL
                                                   AND released_at IS NOT NULL
                                                   AND closed_at IS NOT NULL
                                                   AND launched_at <= released_at
                                                   AND released_at <= closed_at
                                               )
                                           )
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_unicode_ci;


-- =========================================
-- 2. CYCLE REVIEWER OVERRIDE
-- HR can override default L1/L2 reviewers before launch.
-- Final reviewer assignments are snapshotted in employee_cycle.
-- =========================================

CREATE TABLE cycle_reviewer_override (
                                         override_id BIGINT AUTO_INCREMENT PRIMARY KEY,

                                         cycle_id BIGINT NOT NULL,
                                         employee_id BIGINT NOT NULL,

                                         l1_reviewer_id BIGINT NOT NULL,
                                         l2_reviewer_id BIGINT NOT NULL,

                                         reason VARCHAR(500),

                                         created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
                                         created_by BIGINT,
                                         modified_at DATETIME(6),
                                         modified_by BIGINT,

                                         CONSTRAINT uk_cycle_reviewer_override
                                             UNIQUE (cycle_id, employee_id),

                                         CONSTRAINT chk_cycle_reviewer_override_distinct
                                             CHECK (
                                                 employee_id <> l1_reviewer_id
                                                     AND employee_id <> l2_reviewer_id
                                                     AND l1_reviewer_id <> l2_reviewer_id
                                                 ),

                                         CONSTRAINT fk_cycle_reviewer_override_cycle
                                             FOREIGN KEY (cycle_id)
                                                 REFERENCES performance_cycle (cycle_id)
                                                 ON DELETE RESTRICT
                                                 ON UPDATE RESTRICT,

                                         CONSTRAINT fk_cycle_reviewer_override_employee
                                             FOREIGN KEY (employee_id)
                                                 REFERENCES employee (employee_id)
                                                 ON DELETE RESTRICT
                                                 ON UPDATE RESTRICT,

                                         CONSTRAINT fk_cycle_reviewer_override_l1
                                             FOREIGN KEY (l1_reviewer_id)
                                                 REFERENCES employee (employee_id)
                                                 ON DELETE RESTRICT
                                                 ON UPDATE RESTRICT,

                                         CONSTRAINT fk_cycle_reviewer_override_l2
                                             FOREIGN KEY (l2_reviewer_id)
                                                 REFERENCES employee (employee_id)
                                                 ON DELETE RESTRICT
                                                 ON UPDATE RESTRICT
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_unicode_ci;


-- =========================================
-- 3. CYCLE SKIPPED EMPLOYEE
-- Employees excluded when a cycle is launched.
-- Insert-only: records the original skip decision.
-- =========================================

CREATE TABLE cycle_skipped_employee (
                                        skip_id BIGINT AUTO_INCREMENT PRIMARY KEY,

                                        cycle_id BIGINT NOT NULL,
                                        employee_id BIGINT NOT NULL,

                                        reason VARCHAR(500) NOT NULL,

                                        created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
                                        created_by BIGINT,

                                        CONSTRAINT uk_cycle_skipped_employee
                                            UNIQUE (cycle_id, employee_id),

                                        CONSTRAINT fk_cycle_skipped_employee_cycle
                                            FOREIGN KEY (cycle_id)
                                                REFERENCES performance_cycle (cycle_id)
                                                ON DELETE RESTRICT
                                                ON UPDATE RESTRICT,

                                        CONSTRAINT fk_cycle_skipped_employee_employee
                                            FOREIGN KEY (employee_id)
                                                REFERENCES employee (employee_id)
                                                ON DELETE RESTRICT
                                                ON UPDATE RESTRICT
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_unicode_ci;


-- =========================================
-- 4. INDEXES
-- =========================================

CREATE INDEX idx_performance_cycle_status
    ON performance_cycle (status);

CREATE INDEX idx_performance_cycle_period
    ON performance_cycle (review_period_start, review_period_end);

CREATE INDEX idx_cycle_reviewer_override_l1
    ON cycle_reviewer_override (l1_reviewer_id);

CREATE INDEX idx_cycle_reviewer_override_l2
    ON cycle_reviewer_override (l2_reviewer_id);

CREATE INDEX idx_cycle_skipped_employee_employee
    ON cycle_skipped_employee (employee_id);
