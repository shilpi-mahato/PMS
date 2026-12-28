ALTER TABLE evaluation
    ADD COLUMN scoring_method VARCHAR(10),
    ADD CONSTRAINT chk_evaluation_scoring_method CHECK (
        (scoring_method IS NULL
            OR (evaluation_type = 'L3' AND scoring_method IN ('KPI_WISE', 'OVERALL')))
        AND (evaluation_type <> 'L3' OR status <> 'SUBMITTED' OR scoring_method IS NOT NULL));

ALTER TABLE employee_cycle
    ADD COLUMN released_by BIGINT,
    ADD CONSTRAINT fk_employee_cycle_released_by
        FOREIGN KEY (released_by) REFERENCES app_user (user_id),
    ADD CONSTRAINT chk_employee_cycle_release CHECK ((released_at IS NULL) = (released_by IS NULL));

UPDATE designation SET designation_name = 'CEO' WHERE designation_code = 'DIRECTOR';

ALTER TABLE kpi_category ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE kpi ADD COLUMN version BIGINT NOT NULL DEFAULT 0;