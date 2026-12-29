CREATE TEMPORARY TABLE v25_required_permission_guard (
    is_complete TINYINT NOT NULL PRIMARY KEY,
    CONSTRAINT chk_v25_required_permission_setup CHECK (is_complete = 1)
);

INSERT INTO v25_required_permission_guard (is_complete)
SELECT (
    EXISTS (
        SELECT 1 FROM role_master
        WHERE role_code = 'HR_ADMIN' AND is_active = TRUE
    )
    AND EXISTS (
        SELECT 1 FROM permission_master
        WHERE permission_code = 'VIEW' AND is_active = TRUE
    )
    AND EXISTS (
        SELECT 1 FROM permission_master
        WHERE permission_code = 'APPROVE' AND is_active = TRUE
    )
    AND NOT EXISTS (
        SELECT 1 FROM resource_master
        WHERE resource_code = 'KPI_REQUESTS' AND is_active = FALSE
    )
);

DROP TEMPORARY TABLE v25_required_permission_guard;

ALTER TABLE kpi_request
    ADD COLUMN request_type VARCHAR(16) NOT NULL DEFAULT 'EXISTING' AFTER kpi_request_id,
    ADD COLUMN proposed_name VARCHAR(150),
    ADD COLUMN proposed_description VARCHAR(1000),
    ADD COLUMN suggested_category VARCHAR(100),
    ADD COLUMN measurement_criteria VARCHAR(500),
    MODIFY COLUMN kpi_id BIGINT NULL,
    DROP INDEX uk_kpi_request_active,
    DROP COLUMN active_request_marker;

ALTER TABLE kpi_request
    ADD COLUMN active_request_marker TINYINT
        GENERATED ALWAYS AS (
            CASE
                WHEN request_type = 'EXISTING' AND status IN ('PENDING', 'APPROVED') THEN 1
                ELSE NULL
            END
        ) STORED,
    ADD CONSTRAINT uk_kpi_request_active
        UNIQUE (employee_cycle_id, active_request_marker),
    ADD CONSTRAINT chk_kpi_request_type
        CHECK (request_type IN ('EXISTING', 'CUSTOM')),
    ADD CONSTRAINT chk_kpi_request_custom_fields
        CHECK (
            (
                request_type = 'EXISTING'
                AND kpi_id IS NOT NULL
                AND proposed_name IS NULL
                AND proposed_description IS NULL
                AND suggested_category IS NULL
                AND measurement_criteria IS NULL
            )
            OR
            (
                request_type = 'CUSTOM'
                AND proposed_name IS NOT NULL
                AND CHAR_LENGTH(TRIM(proposed_name)) > 0
                AND proposed_description IS NOT NULL
                AND CHAR_LENGTH(TRIM(proposed_description)) > 0
                AND suggested_category IS NOT NULL
                AND CHAR_LENGTH(TRIM(suggested_category)) > 0
                AND measurement_criteria IS NOT NULL
                AND CHAR_LENGTH(TRIM(measurement_criteria)) > 0
                AND (
                    (status IN ('PENDING', 'REJECTED') AND kpi_id IS NULL)
                    OR (status = 'APPROVED' AND kpi_id IS NOT NULL)
                )
            )
        );

CREATE INDEX idx_kpi_request_custom_queue
    ON kpi_request (request_type, status, requested_at);

CREATE INDEX idx_kpi_request_cycle_type
    ON kpi_request (employee_cycle_id, request_type, requested_at);

INSERT INTO resource_master (
    resource_code, resource_name, description, route_path, display_order, show_in_menu, is_active
)
SELECT 'KPI_REQUESTS', 'Custom KPI Requests',
       'Review employee proposals for custom KPIs.', NULL, 90, FALSE, TRUE
WHERE NOT EXISTS (
    SELECT 1 FROM resource_master WHERE resource_code = 'KPI_REQUESTS'
);

INSERT INTO role_resource_permission (role_id, resource_id, permission_id, is_active)
SELECT r.role_id, res.resource_id, p.permission_id, TRUE
FROM role_master r
JOIN resource_master res ON res.resource_code = 'KPI_REQUESTS'
JOIN permission_master p ON p.permission_code IN ('VIEW', 'APPROVE') AND p.is_active = TRUE
WHERE r.role_code = 'HR_ADMIN'
  AND r.is_active = TRUE
ON DUPLICATE KEY UPDATE is_active = TRUE;
