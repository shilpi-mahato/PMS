ALTER TABLE evaluation
    DROP CHECK chk_evaluation_scoring_method;

UPDATE evaluation
SET scoring_method = 'KPI_WISE'
WHERE evaluation_type = 'L3' AND scoring_method IS NULL;

ALTER TABLE evaluation
    ADD CONSTRAINT chk_evaluation_scoring_method CHECK (
        (scoring_method IS NULL
            OR (evaluation_type = 'L3' AND scoring_method IN ('KPI_WISE', 'OVERALL')))
        AND (evaluation_type <> 'L3' OR scoring_method IS NOT NULL));

ALTER TABLE performance_cycle
    DROP CHECK chk_performance_cycle_l3_scoring_method;

ALTER TABLE performance_cycle
    DROP COLUMN l3_scoring_method;
