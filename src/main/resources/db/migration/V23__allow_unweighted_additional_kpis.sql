ALTER TABLE employee_cycle_kpi
    DROP CHECK chk_employee_cycle_kpi_weightage,
    ADD CONSTRAINT chk_employee_cycle_kpi_weightage CHECK (
        (source_type = 'ADDITIONAL' AND category_weightage_snapshot >= 0
            AND category_weightage_snapshot <= 100)
        OR
        (source_type = 'STANDARD' AND category_weightage_snapshot > 0
            AND category_weightage_snapshot <= 100)
    );
