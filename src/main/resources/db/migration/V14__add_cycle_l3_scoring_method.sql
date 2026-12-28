ALTER TABLE performance_cycle
    ADD COLUMN l3_scoring_method VARCHAR(10) NOT NULL DEFAULT 'KPI_WISE',
    ADD CONSTRAINT chk_performance_cycle_l3_scoring_method
        CHECK (l3_scoring_method IN ('KPI_WISE', 'OVERALL'));