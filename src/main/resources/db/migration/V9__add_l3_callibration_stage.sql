-- L3 (director) calibrates after L2. The L3 score becomes the final rating.
ALTER TABLE performance_cycle
    ADD COLUMN l3_review_end DATE NOT NULL AFTER l2_review_end,
    ADD CONSTRAINT chk_performance_cycle_l3_order CHECK (l2_review_end < l3_review_end);

ALTER TABLE cycle_reviewer_override
    ADD COLUMN l3_reviewer_id BIGINT NOT NULL AFTER l2_reviewer_id,
    ADD CONSTRAINT fk_override_l3 FOREIGN KEY (l3_reviewer_id) REFERENCES employee (employee_id),
    ADD CONSTRAINT chk_override_l3_distinct CHECK (
        l3_reviewer_id <> employee_id
        AND l3_reviewer_id <> l1_reviewer_id
        AND l3_reviewer_id <> l2_reviewer_id);

ALTER TABLE employee_cycle
DROP CHECK chk_employee_cycle_status,
    DROP CHECK chk_employee_cycle_final_rating;

ALTER TABLE employee_cycle
    ADD COLUMN l3_reviewer_id BIGINT NOT NULL AFTER l2_reviewer_id,
    ADD CONSTRAINT fk_employee_cycle_l3 FOREIGN KEY (l3_reviewer_id) REFERENCES employee (employee_id),
    ADD CONSTRAINT chk_employee_cycle_l3_distinct CHECK (
        l3_reviewer_id <> employee_id
        AND l3_reviewer_id <> l1_reviewer_id
        AND l3_reviewer_id <> l2_reviewer_id),
    ADD CONSTRAINT chk_employee_cycle_status CHECK (progress_status IN
        ('NOT_STARTED', 'SELF_SUBMITTED', 'L1_SUBMITTED', 'L2_SUBMITTED', 'L3_SUBMITTED', 'RELEASED')),
    ADD CONSTRAINT chk_employee_cycle_final_rating CHECK (
        (progress_status IN ('L3_SUBMITTED', 'RELEASED') AND final_rating IS NOT NULL)
        OR (progress_status NOT IN ('L3_SUBMITTED', 'RELEASED') AND final_rating IS NULL));

ALTER TABLE evaluation DROP CHECK chk_evaluation_type;
ALTER TABLE evaluation
    ADD CONSTRAINT chk_evaluation_type CHECK (evaluation_type IN ('SELF', 'L1', 'L2', 'L3'));
