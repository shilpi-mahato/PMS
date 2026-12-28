
package com.pms.performance_management_system.performance_cycle_management.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

@Embeddable
public record CycleSchedule(

        @NotNull
        @Column(name = "review_period_start")
        LocalDate periodStart,

        @NotNull
        @Column(name = "review_period_end")
        LocalDate periodEnd,

        @NotNull
        @Column(name = "goal_setting_end")
        LocalDate goalSettingEnd,

        @NotNull
        @Column(name = "self_review_end")
        LocalDate selfReviewEnd,

        @NotNull
        @Column(name = "l1_review_end")
        LocalDate l1ReviewEnd,

        @NotNull
        @Column(name = "l2_review_end")
        LocalDate l2ReviewEnd,

        @NotNull
        @Column(name = "l3_review_end")
        LocalDate l3ReviewEnd
) {

    /**
     * Returns a validation error message when the schedule is invalid.
     * Returns null when all schedule rules are satisfied.
     */
    public String problem(LocalDate today) {

        if (today == null
                || periodStart == null
                || periodEnd == null
                || goalSettingEnd == null
                || selfReviewEnd == null
                || l1ReviewEnd == null
                || l2ReviewEnd == null
                || l3ReviewEnd == null) {
            return "All cycle dates are required.";
        }

        if (!periodStart.isBefore(periodEnd)) {
            return "Review period start must be before review period end.";
        }

        if (goalSettingEnd.isBefore(today)) {
            return "Deadlines cannot be in the past.";
        }

        boolean deadlinesOrdered =
                goalSettingEnd.isBefore(selfReviewEnd)
                        && selfReviewEnd.isBefore(l1ReviewEnd)
                        && l1ReviewEnd.isBefore(l2ReviewEnd)
                        && l2ReviewEnd.isBefore(l3ReviewEnd);

        if (!deadlinesOrdered) {
            return "Deadlines must follow this order: "
                    + "goal setting, self-review, L1, L2, and L3.";
        }

        return null;
    }
}
