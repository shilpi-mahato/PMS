ALTER TABLE employee_cycle
    ADD COLUMN goal_setting_completed BOOLEAN NULL,
    ADD COLUMN goal_setting_completed_at DATETIME(6) NULL,
    ADD CONSTRAINT chk_employee_cycle_goal_setting_completion CHECK (
        goal_setting_completed IS NULL
        OR (goal_setting_completed = FALSE AND goal_setting_completed_at IS NULL)
        OR (goal_setting_completed = TRUE AND goal_setting_completed_at IS NOT NULL)
    ),
    ADD INDEX idx_employee_cycle_goal_setting_reminder
        (cycle_id, goal_setting_completed, removed_at);
