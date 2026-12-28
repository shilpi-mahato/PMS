package com.pms.performance_management_system.appraisal.domain;


import java.util.Optional;

/** The four review stages, in order. Column names come only from this enum, so they are safe in SQL. */
public enum Stage {
    SELF("NOT_STARTED", "SELF_SUBMITTED", "self_review_end", "employee_id"),
    L1("SELF_SUBMITTED", "L1_SUBMITTED", "l1_review_end", "l1_reviewer_id"),
    L2("L1_SUBMITTED", "L2_SUBMITTED", "l2_review_end", "l2_reviewer_id"),
    L3("L2_SUBMITTED", "L3_SUBMITTED", "l3_review_end", "l3_reviewer_id");

    public final String waitingStatus;
    public final String doneStatus;
    public final String deadlineColumn;
    public final String reviewerColumn;

    Stage(String waitingStatus, String doneStatus, String deadlineColumn, String reviewerColumn) {
        this.waitingStatus = waitingStatus;
        this.doneStatus = doneStatus;
        this.deadlineColumn = deadlineColumn;
        this.reviewerColumn = reviewerColumn;
    }

    /** The stage an employee in this status is waiting for, if any. */
    public static Optional<Stage> waitingFor(String progressStatus) {
        for (Stage stage : values()) {
            if (stage.waitingStatus.equals(progressStatus)) {
                return Optional.of(stage);
            }
        }
        return Optional.empty();
    }

    public static int completedStages(String progressStatus) {
        return waitingFor(progressStatus)
                .map(Stage::ordinal)
                .orElse(values().length);
    }

    public Optional<Stage> next() {
        return ordinal() + 1 < values().length ? Optional.of(values()[ordinal() + 1]) : Optional.empty();
    }
}
