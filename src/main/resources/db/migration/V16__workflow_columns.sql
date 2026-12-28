-- Draft value for L3 "overall" scoring (overall_score must stay NULL until submitted).
ALTER TABLE evaluation
    ADD COLUMN draft_overall_score DECIMAL(4,2),
    ADD CONSTRAINT chk_evaluation_draft_score
        CHECK (draft_overall_score IS NULL OR draft_overall_score BETWEEN 1 AND 5);

-- Optimistic locking for edits that previously overwrote each other.
ALTER TABLE designation ADD COLUMN mapping_version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE employee ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
