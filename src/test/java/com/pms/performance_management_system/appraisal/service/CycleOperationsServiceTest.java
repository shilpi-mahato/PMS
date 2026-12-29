package com.pms.performance_management_system.appraisal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.pms.performance_management_system.appraisal.domain.Stage;
import com.pms.performance_management_system.common.Db.Db;
import com.pms.performance_management_system.common.Db.Row;
import com.pms.performance_management_system.common.audit.AuditLog;
import com.pms.performance_management_system.common.exception_handling.BusinessRuleException;
import com.pms.performance_management_system.common.exception_handling.ConflictException;
import com.pms.performance_management_system.common.security.CurrentUser;
import com.pms.performance_management_system.notification.NotificationService;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class CycleOperationsServiceTest {

    @Test
    void progressBuildsOverdueItemsFromTheJoinedRows() {
        Db db = mock(Db.class);
        EmployeeCycles employeeCycles = mock(EmployeeCycles.class);
        CycleOperationsService service = new CycleOperationsService(
                db,
                employeeCycles,
                mock(ReleaseReadiness.class),
                mock(CurrentUser.class),
                mock(NotificationService.class),
                mock(AuditLog.class),
                Clock.fixed(Instant.parse("2026-12-28T12:00:00Z"), ZoneId.of("Asia/Kolkata"))
        );
        LocalDate dueDate = LocalDate.of(2026, 12, 20);
        when(db.list(contains("LEFT JOIN evaluation v"), eq(5L))).thenReturn(List.of(new Row(Map.of(
                "employee_cycle_id", 12L,
                "progress_status", "SELF_SUBMITTED",
                "employee_code", "E001",
                "employee_name", "Example Employee",
                "due_date", dueDate
        ))));
        when(db.list(contains("FROM cycle_skipped_employee"), eq(5L))).thenReturn(List.of());
        when(db.list(contains("JOIN evaluation v ON v.employee_cycle_id"), eq(5L))).thenReturn(List.of());

        var result = service.progress(5L);

        assertThat(result.counts()).containsEntry("SELF_SUBMITTED", 1L);
        assertThat(result.percentComplete()).isEqualTo(25);
        assertThat(result.overdue()).containsExactly(new CycleOperationsService.Overdue(
                12L, "E001", "Example Employee", Stage.L1, dueDate
        ));
        verifyNoInteractions(employeeCycles);
    }

    @Test
    void extendingAnEarlierStageCascadesTheSameDaysToAllLaterDeadlines() {
        Db db = mock(Db.class);
        CurrentUser currentUser = mock(CurrentUser.class);
        LocalDate goal = LocalDate.of(2026, 12, 30);
        LocalDate self = LocalDate.of(2027, 1, 4);
        LocalDate l1 = LocalDate.of(2027, 1, 9);
        LocalDate l2 = LocalDate.of(2027, 1, 14);
        LocalDate l3 = LocalDate.of(2027, 1, 19);
        when(db.find(contains("FOR UPDATE"), eq(5L))).thenReturn(Optional.of(new Row(Map.of(
                "cycle_id", 5L,
                "status", "LAUNCHED",
                "goal_setting_end", goal,
                "self_review_end", self,
                "l1_review_end", l1,
                "l2_review_end", l2,
                "l3_review_end", l3
        ))));
        when(currentUser.userId()).thenReturn(9L);
        CycleOperationsService service = new CycleOperationsService(
                db, mock(EmployeeCycles.class), mock(ReleaseReadiness.class), currentUser,
                mock(NotificationService.class), mock(AuditLog.class),
                Clock.fixed(Instant.parse("2026-12-28T12:00:00Z"), ZoneId.of("Asia/Kolkata"))
        );

        service.extend(5L, null, Map.of(Stage.SELF, LocalDate.of(2027, 1, 10)));

        verify(db).update(
                contains("UPDATE performance_cycle SET goal_setting_end = ?"),
                eq(goal), eq(LocalDate.of(2027, 1, 10)), eq(LocalDate.of(2027, 1, 15)),
                eq(LocalDate.of(2027, 1, 20)), eq(LocalDate.of(2027, 1, 25)),
                any(), eq(9L), eq(5L)
        );
    }

    @Test
    void extendingGoalSettingCascadesTheSameDaysThroughAllReviewStages() {
        Db db = mock(Db.class);
        CurrentUser currentUser = mock(CurrentUser.class);
        LocalDate goal = LocalDate.of(2026, 12, 30);
        when(db.find(contains("FOR UPDATE"), eq(5L))).thenReturn(Optional.of(new Row(Map.of(
                "cycle_id", 5L,
                "status", "LAUNCHED",
                "goal_setting_end", goal,
                "self_review_end", LocalDate.of(2027, 1, 4),
                "l1_review_end", LocalDate.of(2027, 1, 9),
                "l2_review_end", LocalDate.of(2027, 1, 14),
                "l3_review_end", LocalDate.of(2027, 1, 19)
        ))));
        when(currentUser.userId()).thenReturn(9L);
        CycleOperationsService service = new CycleOperationsService(
                db, mock(EmployeeCycles.class), mock(ReleaseReadiness.class), currentUser,
                mock(NotificationService.class), mock(AuditLog.class),
                Clock.fixed(Instant.parse("2026-12-28T12:00:00Z"), ZoneId.of("Asia/Kolkata"))
        );

        service.extend(5L, goal.plusDays(2), Map.of());

        verify(db).update(
                contains("UPDATE performance_cycle SET goal_setting_end = ?"),
                eq(goal.plusDays(2)), eq(LocalDate.of(2027, 1, 6)), eq(LocalDate.of(2027, 1, 11)),
                eq(LocalDate.of(2027, 1, 16)), eq(LocalDate.of(2027, 1, 21)),
                any(), eq(9L), eq(5L)
        );
    }

    @Test
    void rejectsShorteningAnExistingDeadlineWithoutUpdatingTheCycle() {
        Db db = mock(Db.class);
        LocalDate goal = LocalDate.of(2026, 12, 30);
        when(db.find(contains("FOR UPDATE"), eq(5L))).thenReturn(Optional.of(new Row(Map.of(
                "cycle_id", 5L,
                "status", "LAUNCHED",
                "goal_setting_end", goal,
                "self_review_end", LocalDate.of(2027, 1, 4),
                "l1_review_end", LocalDate.of(2027, 1, 9),
                "l2_review_end", LocalDate.of(2027, 1, 14),
                "l3_review_end", LocalDate.of(2027, 1, 19)
        ))));
        CycleOperationsService service = new CycleOperationsService(
                db, mock(EmployeeCycles.class), mock(ReleaseReadiness.class), mock(CurrentUser.class),
                mock(NotificationService.class),
                mock(AuditLog.class),
                Clock.fixed(Instant.parse("2026-12-28T12:00:00Z"), ZoneId.of("Asia/Kolkata"))
        );

        assertThatThrownBy(() -> service.extend(5L, null,
                Map.of(Stage.SELF, LocalDate.of(2027, 1, 3))))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("not shortened");

        verify(db, never()).update(contains("UPDATE performance_cycle SET goal_setting_end"), any(Object[].class));
    }

    @Test
    void acceptsTodayAsTheNewDeadlineAndCascadesEveryLaterStage() {
        Db db = mock(Db.class);
        CurrentUser currentUser = mock(CurrentUser.class);
        LocalDate today = LocalDate.of(2026, 12, 28);
        when(db.find(contains("FOR UPDATE"), eq(5L))).thenReturn(Optional.of(new Row(Map.of(
                "cycle_id", 5L,
                "status", "LAUNCHED",
                "goal_setting_end", today.minusDays(3),
                "self_review_end", today.minusDays(1),
                "l1_review_end", today,
                "l2_review_end", today.plusDays(1),
                "l3_review_end", today.plusDays(2)
        ))));
        when(currentUser.userId()).thenReturn(9L);
        CycleOperationsService service = new CycleOperationsService(
                db, mock(EmployeeCycles.class), mock(ReleaseReadiness.class), currentUser,
                mock(NotificationService.class), mock(AuditLog.class),
                Clock.fixed(Instant.parse("2026-12-28T12:00:00Z"), ZoneId.of("Asia/Kolkata"))
        );

        service.extend(5L, null, Map.of(Stage.SELF, today));

        verify(db).update(
                contains("UPDATE performance_cycle SET goal_setting_end = ?"),
                eq(today.minusDays(3)), eq(today), eq(today.plusDays(1)),
                eq(today.plusDays(2)), eq(today.plusDays(3)), any(), eq(9L), eq(5L)
        );
    }

    @Test
    void rejectsCascadesPastTheDatabaseDateLimitWithoutWritingAnyScheduleChanges() {
        Db db = mock(Db.class);
        LocalDate goal = LocalDate.of(9999, 12, 20);
        when(db.find(contains("FOR UPDATE"), eq(5L))).thenReturn(Optional.of(new Row(Map.of(
                "cycle_id", 5L,
                "status", "LAUNCHED",
                "goal_setting_end", goal,
                "self_review_end", goal.plusDays(2),
                "l1_review_end", goal.plusDays(4),
                "l2_review_end", goal.plusDays(6),
                "l3_review_end", goal.plusDays(8)
        ))));
        CycleOperationsService service = new CycleOperationsService(
                db, mock(EmployeeCycles.class), mock(ReleaseReadiness.class), mock(CurrentUser.class),
                mock(NotificationService.class),
                mock(AuditLog.class),
                Clock.fixed(Instant.parse("2026-12-28T12:00:00Z"), ZoneId.of("Asia/Kolkata"))
        );

        assertThatThrownBy(() -> service.extend(5L, goal.plusDays(4), Map.of()))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("supported date range");

        verify(db, never()).update(anyString(), any(Object[].class));
    }

    @Test
    void allowsCascadeEndingOnTheMaximumSupportedDatabaseDate() {
        Db db = mock(Db.class);
        CurrentUser currentUser = mock(CurrentUser.class);
        LocalDate goal = LocalDate.of(9999, 12, 20);
        when(db.find(contains("FOR UPDATE"), eq(5L))).thenReturn(Optional.of(new Row(Map.of(
                "cycle_id", 5L,
                "status", "LAUNCHED",
                "goal_setting_end", goal,
                "self_review_end", goal.plusDays(2),
                "l1_review_end", goal.plusDays(4),
                "l2_review_end", goal.plusDays(6),
                "l3_review_end", goal.plusDays(8)
        ))));
        when(currentUser.userId()).thenReturn(9L);
        CycleOperationsService service = new CycleOperationsService(
                db, mock(EmployeeCycles.class), mock(ReleaseReadiness.class), currentUser,
                mock(NotificationService.class), mock(AuditLog.class),
                Clock.fixed(Instant.parse("2026-12-28T12:00:00Z"), ZoneId.of("Asia/Kolkata"))
        );

        service.extend(5L, goal.plusDays(3), Map.of());

        verify(db).update(
                contains("UPDATE performance_cycle SET goal_setting_end = ?"),
                eq(goal.plusDays(3)), eq(goal.plusDays(5)), eq(goal.plusDays(7)),
                eq(goal.plusDays(9)), eq(LocalDate.of(9999, 12, 31)),
                any(), eq(9L), eq(5L)
        );
    }

    @Test
    void reopeningL3KeepsTheEvaluationScoringMethod() {
        Db db = mock(Db.class);
        EmployeeCycles employeeCycles = mock(EmployeeCycles.class);
        CurrentUser currentUser = mock(CurrentUser.class);
        CycleOperationsService service = new CycleOperationsService(
                db,
                employeeCycles,
                mock(ReleaseReadiness.class),
                currentUser,
                mock(NotificationService.class),
                mock(AuditLog.class),
                Clock.systemUTC()
        );
        Row employeeCycle = new Row(Map.of(
                "employee_cycle_id", 12L,
                "cycle_id", 5L,
                "cycle_status", "LAUNCHED",
                "progress_status", "L3_SUBMITTED",
                "goal_setting_end", LocalDate.now().minusDays(10),
                "l2_review_end", LocalDate.now().minusDays(1),
                "l3_review_end", LocalDate.now().plusDays(1),
                "l3_reviewer_id", 8L,
                "employee_name", "Example Employee",
                "cycle_name", "Midyear"
        ));
        when(employeeCycles.lock(12L)).thenReturn(employeeCycle);
        when(db.count(contains("status IN ('SUBMITTED', 'MISSED')"), eq(12L), eq("L3")))
                .thenReturn(1L);
        when(currentUser.userId()).thenReturn(9L);

        service.reopen(12L, com.pms.performance_management_system.appraisal.domain.Stage.L3,
                "Correction", LocalDate.now().plusDays(2));

        verify(db).update(
                contains("auto_submitted = FALSE, due_date_override = ?"),
                eq(LocalDate.now().plusDays(2)), any(), eq(9L), eq(12L), eq("L3")
        );
        verify(db, never()).update(contains("scoring_method = NULL"), any(Object[].class));
    }

    @Test
    void allowsReopeningBeforeTheNextCycleStageDeadline() {
        Db db = mock(Db.class);
        EmployeeCycles employeeCycles = mock(EmployeeCycles.class);
        CurrentUser currentUser = mock(CurrentUser.class);
        LocalDate today = LocalDate.now();
        Row employeeCycle = new Row(Map.ofEntries(
                Map.entry("employee_cycle_id", 12L),
                Map.entry("cycle_id", 5L),
                Map.entry("cycle_status", "LAUNCHED"),
                Map.entry("progress_status", "SELF_SUBMITTED"),
                Map.entry("goal_setting_end", today.minusDays(5)),
                Map.entry("self_review_end", today.minusDays(1)),
                Map.entry("l1_review_end", today.plusDays(2)),
                Map.entry("l2_review_end", today.plusDays(7)),
                Map.entry("l3_review_end", today.plusDays(12)),
                Map.entry("l1_reviewer_id", 8L),
                Map.entry("employee_name", "Example Employee")
        ));
        when(employeeCycles.lock(12L)).thenReturn(employeeCycle);
        when(db.count(contains("status IN ('SUBMITTED', 'MISSED')"), eq(12L), eq("L1"))).thenReturn(1L);
        when(currentUser.userId()).thenReturn(9L);
        CycleOperationsService service = new CycleOperationsService(
                db, employeeCycles, mock(ReleaseReadiness.class), currentUser,
                mock(NotificationService.class), mock(AuditLog.class), Clock.systemDefaultZone());
        LocalDate reopenedDeadline = today.plusDays(1);

        service.reopen(12L, Stage.L1, "Correction", reopenedDeadline);

        verify(db).update(contains("due_date_override = ?"), eq(reopenedDeadline),
                any(), eq(9L), eq(12L), eq("L1"));
    }

    @Test
    void rejectsReopeningBeyondTheNextCycleStageDeadline() {
        Db db = mock(Db.class);
        EmployeeCycles employeeCycles = mock(EmployeeCycles.class);
        LocalDate today = LocalDate.now();
        when(employeeCycles.lock(12L)).thenReturn(new Row(Map.ofEntries(
                Map.entry("employee_cycle_id", 12L),
                Map.entry("cycle_id", 5L),
                Map.entry("cycle_status", "LAUNCHED"),
                Map.entry("progress_status", "SELF_SUBMITTED"),
                Map.entry("goal_setting_end", today.minusDays(5)),
                Map.entry("self_review_end", today.minusDays(1)),
                Map.entry("l1_review_end", today.plusDays(2)),
                Map.entry("l2_review_end", today.plusDays(7)),
                Map.entry("l3_review_end", today.plusDays(12))
        )));
        CycleOperationsService service = new CycleOperationsService(
                db, employeeCycles, mock(ReleaseReadiness.class), mock(CurrentUser.class),
                mock(NotificationService.class), mock(AuditLog.class), Clock.systemDefaultZone());

        assertThatThrownBy(() -> service.reopen(
                12L, Stage.L1, "Correction", today.plusDays(7)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("conflicts with the L2 deadline")
                .hasMessageContaining("extend the cycle deadlines first");

        verify(db, never()).update(anyString(), any(Object[].class));
    }

    @Test
    void releasesAfterEveryRequiredEvaluationHasAValidScore() {
        Db db = mock(Db.class);
        CurrentUser currentUser = mock(CurrentUser.class);
        ReleaseReadiness readiness = mock(ReleaseReadiness.class);
        NotificationService notifications = mock(NotificationService.class);
        AuditLog audit = mock(AuditLog.class);
        CycleOperationsService service = new CycleOperationsService(
                db,
                mock(EmployeeCycles.class),
                readiness,
                currentUser,
                notifications,
                audit,
                Clock.systemUTC()
        );
        when(db.find(contains("FOR UPDATE"), eq(5L))).thenReturn(Optional.of(new Row(Map.of(
                "cycle_id", 5L,
                "status", "LAUNCHED",
                "cycle_name", "Midyear"
        ))));
        when(readiness.incompleteByCycleIds(List.of(5L))).thenReturn(Map.of());
        when(db.list(contains("SELECT employee_cycle_id, employee_id"), eq(5L))).thenReturn(List.of(new Row(Map.of(
                "employee_cycle_id", 17L,
                "employee_id", 31L
        ))));
        when(currentUser.userId()).thenReturn(9L);

        service.release(5L);

        verify(db).find(contains("FOR UPDATE"), eq(5L));
        verify(db, times(2)).update(anyString(), any(Object[].class));
        verify(audit).record("CYCLE", 5L, "RELEASE", 9L, "1 employee results released");
        verify(notifications).notify(eq(31L), eq("RELEASED"), anyString(), anyString(),
                eq(5L), eq(17L), eq("RELEASE:17"));
    }

    @Test
    void blocksReleaseWhenL3ReviewIsIncomplete() {
        Db db = mock(Db.class);
        ReleaseReadiness readiness = mock(ReleaseReadiness.class);
        CycleOperationsService service = new CycleOperationsService(
                db,
                mock(EmployeeCycles.class),
                readiness,
                mock(CurrentUser.class),
                mock(NotificationService.class),
                mock(AuditLog.class),
                Clock.systemUTC()
        );
        when(db.find(contains("FOR UPDATE"), eq(5L))).thenReturn(Optional.of(new Row(Map.of(
                "cycle_id", 5L,
                "status", "LAUNCHED"
        ))));
        when(readiness.incompleteByCycleIds(List.of(5L))).thenReturn(Map.of(5L, List.of(
                new ReleaseReadiness.IncompleteEmployee("EMP001", List.of("L3 Review (not submitted)"))
        )));

        assertThatThrownBy(() -> service.release(5L))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("EMP001")
                .hasMessageContaining("L3 Review (not submitted)");

        verify(db, never()).update(anyString(), any(Object[].class));
    }

    @Test
    void blocksReleaseWhenAReviewWasMissed() {
        Db db = mock(Db.class);
        ReleaseReadiness readiness = mock(ReleaseReadiness.class);
        CycleOperationsService service = new CycleOperationsService(
                db,
                mock(EmployeeCycles.class),
                readiness,
                mock(CurrentUser.class),
                mock(NotificationService.class),
                mock(AuditLog.class),
                Clock.systemUTC()
        );
        when(db.find(contains("FOR UPDATE"), eq(5L))).thenReturn(Optional.of(new Row(Map.of(
                "cycle_id", 5L,
                "status", "LAUNCHED"
        ))));
        when(readiness.incompleteByCycleIds(List.of(5L))).thenReturn(Map.of(5L, List.of(
                new ReleaseReadiness.IncompleteEmployee("EMP002", List.of("L2 Review (missed)"))
        )));

        assertThatThrownBy(() -> service.release(5L))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("EMP002")
                .hasMessageContaining("L2 Review (missed)");

        verify(db, never()).update(anyString(), any(Object[].class));
    }
}
