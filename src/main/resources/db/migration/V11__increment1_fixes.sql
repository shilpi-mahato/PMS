-- Restore the rating range that V9 dropped
ALTER TABLE employee_cycle DROP CHECK chk_employee_cycle_final_rating;
ALTER TABLE employee_cycle ADD CONSTRAINT chk_employee_cycle_final_rating CHECK (
    (progress_status IN ('L3_SUBMITTED', 'RELEASED')
        AND final_rating IS NOT NULL AND final_rating BETWEEN 1 AND 5)
        OR (progress_status NOT IN ('L3_SUBMITTED', 'RELEASED') AND final_rating IS NULL));

-- Account used as created_by for jobs; it can never log in
INSERT INTO app_user (username, password_hash, account_type, employee_id, is_enabled)
VALUES ('SYSTEM_JOB', '{disabled}', 'SYSTEM', NULL, FALSE);

-- People who are not appraised (no full reviewer chain)
ALTER TABLE employee ADD COLUMN is_appraisal_exempt BOOLEAN NOT NULL DEFAULT FALSE;
UPDATE employee SET is_appraisal_exempt = TRUE WHERE tech_lead_id IS NULL OR manager_id IS NULL;

-- Retire the V8 Engineering data, replaced by Technical in V10
UPDATE designation g JOIN department d ON d.department_id = g.department_id
    SET g.is_active = FALSE WHERE d.department_code = 'ENG';
UPDATE kpi_category c JOIN department d ON d.department_id = c.department_id
    SET c.is_active = FALSE WHERE d.department_code = 'ENG';
UPDATE department SET is_active = FALSE WHERE department_code = 'ENG';