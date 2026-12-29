package com.pms.performance_management_system.appraisal.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pms.performance_management_system.appraisal.domain.Stage;
import com.pms.performance_management_system.common.Db.Db;
import com.pms.performance_management_system.common.Db.Row;
import com.pms.performance_management_system.common.audit.AuditLog;
import com.pms.performance_management_system.notification.NotificationService;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import org.junit.jupiter.api.Test;

class DeadlineServiceTest {

    private static final Clock CLOCK =
            Clock.fixed(Instant.parse("2026-12-28T12:00:00Z"), ZoneId.of("Asia/Kolkata"));

    @Test
    void expiresOnlyLegacyAdditionalKpiRequests() {
        Db db = mock(Db.class);
        when(db.find(contains("SYSTEM_JOB"))).thenReturn(
                java.util.Optional.of(new Row(Map.of("user_id", 99L))));
        DeadlineService service = new DeadlineService(
                db, mock(EmployeeCycles.class), mock(AppraisalService.class),
                mock(NotificationService.class), mock(AuditLog.class), CLOCK);

        service.housekeeping();

        verify(db).update(contains("q.request_type = 'EXISTING'"), any(Object[].class));
    }

    @Test
    void shouldMarkOverdueDraftMissedWhenAutoSubmitIsIncomplete() {
        Db db = mock(Db.class);
        EmployeeCycles employeeCycles = mock(EmployeeCycles.class);
        AppraisalService appraisals = mock(AppraisalService.class);
        NotificationService notifications = mock(NotificationService.class);
        AuditLog audit = mock(AuditLog.class);
        Row employeeCycle = employeeCycle("NOT_STARTED");
        Row evaluation = new Row(Map.of("evaluation_id", 23L, "status", "DRAFT"));
        when(employeeCycles.lock(12L)).thenReturn(employeeCycle);
        when(employeeCycles.dueDate(employeeCycle, Stage.SELF)).thenReturn(LocalDate.of(2026, 12, 27));
        when(appraisals.findOrCreate(employeeCycle, Stage.SELF, null)).thenReturn(evaluation);
        when(appraisals.submit(employeeCycle, Stage.SELF, true, null)).thenReturn(false);
        DeadlineService service = new DeadlineService(db, employeeCycles, appraisals, notifications, audit, CLOCK);

        service.processOverdue(12L);

        verify(db).update(eq("UPDATE evaluation SET status = 'MISSED', version = version + 1 WHERE evaluation_id = ?"),
                eq(23L));
        verify(audit).record("EVALUATION", 23L, "MISSED", null, "SELF");
        verify(notifications).notifyHr(eq("MISSED"), eq("A review deadline was missed"),
                contains("SELF review"), eq(5L), eq(12L), contains("MISSED:12:SELF"));
    }

    @Test
    void shouldLeaveNotYetDueReviewUnchanged() {
        Db db = mock(Db.class);
        EmployeeCycles employeeCycles = mock(EmployeeCycles.class);
        AppraisalService appraisals = mock(AppraisalService.class);
        Row employeeCycle = employeeCycle("NOT_STARTED");
        when(employeeCycles.lock(12L)).thenReturn(employeeCycle);
        when(employeeCycles.dueDate(employeeCycle, Stage.SELF)).thenReturn(LocalDate.of(2026, 12, 28));
        DeadlineService service = new DeadlineService(
                db, employeeCycles, appraisals, mock(NotificationService.class), mock(AuditLog.class), CLOCK);

        service.processOverdue(12L);

        verify(appraisals, never()).findOrCreate(any(), any(), any());
        verify(db, never()).update(anyString(), any(Object[].class));
    }

    @Test
    void shouldRemindAssignedReviewerThreeDaysBeforeDeadline() {
        Db db = mock(Db.class);
        EmployeeCycles employeeCycles = mock(EmployeeCycles.class);
        NotificationService notifications = mock(NotificationService.class);
        Row employeeCycle = employeeCycle("NOT_STARTED");
        when(employeeCycles.get(12L)).thenReturn(employeeCycle);
        when(employeeCycles.lock(12L)).thenReturn(employeeCycle);
        when(employeeCycles.dueDate(employeeCycle, Stage.SELF)).thenReturn(LocalDate.of(2026, 12, 31));
        DeadlineService service = new DeadlineService(
                db, employeeCycles, mock(AppraisalService.class), notifications, mock(AuditLog.class), CLOCK);

        service.remind(12L);

        verify(notifications).notify(7L, "REMINDER", "Review deadline approaching",
                "The SELF review for Example Employee is due on 2026-12-31.", 5L, 12L,
                "REMIND:12:SELF:2026-12-31:3");
    }

    @Test
    void remindsIncompleteGoalSettingThreeDaysBeforeItsDeadline() {
        Db db = mock(Db.class);
        EmployeeCycles employeeCycles = mock(EmployeeCycles.class);
        NotificationService notifications = mock(NotificationService.class);
        Row employeeCycle = employeeCycle("NOT_STARTED");
        when(employeeCycles.lock(12L)).thenReturn(employeeCycle);
        DeadlineService service = new DeadlineService(
                db, employeeCycles, mock(AppraisalService.class), notifications, mock(AuditLog.class), CLOCK);

        service.remindGoalSetting(12L);

        verify(notifications).notify(7L, "GOAL_SETTING_REMINDER", "Goal-setting deadline approaching",
                "Complete goal setting for Midyear by 2026-12-31.", 5L, 12L,
                "GOAL_SETTING:12:2026-12-31:3");
    }

    @Test
    void skipsGoalSettingReminderWhenAlreadyCompleteOrCycleClosed() {
        Db db = mock(Db.class);
        EmployeeCycles employeeCycles = mock(EmployeeCycles.class);
        NotificationService notifications = mock(NotificationService.class);
        Row completed = new Row(Map.of(
                "employee_cycle_id", 12L,
                "cycle_id", 5L,
                "cycle_status", "LAUNCHED",
                "progress_status", "NOT_STARTED",
                "employee_id", 7L,
                "employment_status", "ACTIVE",
                "employee_name", "Example Employee",
                "cycle_name", "Midyear",
                "goal_setting_end", LocalDate.of(2026, 12, 31),
                "goal_setting_completed", true
        ));
        Row closed = new Row(Map.of(
                "employee_cycle_id", 13L,
                "cycle_id", 5L,
                "cycle_status", "RELEASED",
                "progress_status", "NOT_STARTED",
                "employee_id", 7L,
                "employment_status", "ACTIVE",
                "employee_name", "Example Employee",
                "cycle_name", "Midyear",
                "goal_setting_end", LocalDate.of(2026, 12, 31),
                "goal_setting_completed", false
        ));
        when(employeeCycles.lock(12L)).thenReturn(completed);
        when(employeeCycles.lock(13L)).thenReturn(closed);
        DeadlineService service = new DeadlineService(
                db, employeeCycles, mock(AppraisalService.class), notifications, mock(AuditLog.class), CLOCK);

        service.remindGoalSetting(12L);
        service.remindGoalSetting(13L);

        verify(notifications, never()).notify(
                anyLong(), anyString(), anyString(), anyString(), any(), any(), anyString());
    }

    private static Row employeeCycle(String progressStatus) {
        return new Row(Map.ofEntries(
                Map.entry("employee_cycle_id", 12L),
                Map.entry("cycle_id", 5L),
                Map.entry("cycle_status", "LAUNCHED"),
                Map.entry("progress_status", progressStatus),
                Map.entry("employee_name", "Example Employee"),
                Map.entry("cycle_name", "Midyear"),
                Map.entry("employee_id", 7L),
                Map.entry("self_reviewer_id", 7L),
                Map.entry("employment_status", "ACTIVE"),
                Map.entry("goal_setting_end", LocalDate.of(2026, 12, 31)),
                Map.entry("goal_setting_completed", false)
        ));
    }
}
