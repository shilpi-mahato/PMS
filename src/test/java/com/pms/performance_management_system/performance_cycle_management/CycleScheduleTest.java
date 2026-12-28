
package com.pms.performance_management_system.performance_cycle_management;

import static org.assertj.core.api.Assertions.assertThat;

import com.pms.performance_management_system.performance_cycle_management.entity.CycleSchedule;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class CycleScheduleTest {

    private final LocalDate today = LocalDate.of(2027, 4, 1);

    @Test
    void acceptsDatesInCorrectOrder() {
        assertThat(validSchedule().problem(today)).isNull();
    }

    @Test
    void rejectsPeriodStartAfterPeriodEnd() {
        CycleSchedule schedule = new CycleSchedule(
                today.plusYears(1),
                today,
                today.plusDays(5),
                today.plusDays(10),
                today.plusDays(15),
                today.plusDays(20),
                today.plusDays(25)
        );

        assertThat(schedule.problem(today))
                .isEqualTo("Review period start must be before review period end.");
    }

    @Test
    void rejectsDeadlineInThePast() {
        CycleSchedule schedule = new CycleSchedule(
                today,
                today.plusYears(1),
                today.minusDays(1),
                today.plusDays(10),
                today.plusDays(15),
                today.plusDays(20),
                today.plusDays(25)
        );

        assertThat(schedule.problem(today))
                .isEqualTo("Deadlines cannot be in the past.");
    }

    @Test
    void rejectsL1DeadlineAfterL2Deadline() {
        CycleSchedule schedule = new CycleSchedule(
                today,
                today.plusYears(1),
                today.plusDays(5),
                today.plusDays(10),
                today.plusDays(20),
                today.plusDays(15),
                today.plusDays(25)
        );

        assertThat(schedule.problem(today))
                .isEqualTo(
                        "Deadlines must follow this order: "
                                + "goal setting, self-review, L1, L2, and L3."
                );
    }

    @Test
    void rejectsL3DeadlineBeforeL2Deadline() {
        CycleSchedule schedule = new CycleSchedule(
                today,
                today.plusYears(1),
                today.plusDays(5),
                today.plusDays(10),
                today.plusDays(15),
                today.plusDays(25),
                today.plusDays(20)
        );

        assertThat(schedule.problem(today)).isNotNull();
    }

    @Test
    void rejectsMissingDates() {
        CycleSchedule schedule = new CycleSchedule(
                today,
                today.plusYears(1),
                today.plusDays(5),
                today.plusDays(10),
                today.plusDays(15),
                null,
                today.plusDays(25)
        );

        assertThat(schedule.problem(today))
                .isEqualTo("All cycle dates are required.");
    }

    private CycleSchedule validSchedule() {
        return new CycleSchedule(
                today,
                today.plusYears(1),
                today.plusDays(5),
                today.plusDays(10),
                today.plusDays(15),
                today.plusDays(20),
                today.plusDays(25)
        );
    }
}
