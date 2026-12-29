package com.pms.performance_management_system.appraisal.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pms.performance_management_system.common.Db.Db;
import com.pms.performance_management_system.common.Db.Row;
import com.pms.performance_management_system.common.audit.AuditLog;
import com.pms.performance_management_system.common.exception_handling.BusinessRuleException;
import com.pms.performance_management_system.common.security.CurrentUser;
import com.pms.performance_management_system.notification.NotificationService;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ReviewerServiceTest {

    @Test
    void shouldExcludeTheCeoFromDraftAppraisalAssignments() {
        Db db = mock(Db.class);
        when(db.find(contains("FROM performance_cycle"), eq(5L)))
                .thenReturn(Optional.of(new Row(Map.of("cycle_id", 5L, "status", "DRAFT"))));
        ReviewerService service = new ReviewerService(
                db, mock(CurrentUser.class), mock(NotificationService.class), mock(AuditLog.class),
                Clock.systemUTC());

        service.list(5L, "", 0, 20);

        verify(db).list(contains("d.designation_code <> 'DIRECTOR'"), any(Object[].class));
    }

    @Test
    void shouldFilterLaunchedAssignmentsUsingTheCycleDesignationSnapshot() {
        Db db = mock(Db.class);
        when(db.find(contains("FROM performance_cycle"), eq(5L)))
                .thenReturn(Optional.of(new Row(Map.of("cycle_id", 5L, "status", "LAUNCHED"))));
        ReviewerService service = new ReviewerService(
                db, mock(CurrentUser.class), mock(NotificationService.class), mock(AuditLog.class),
                Clock.systemUTC());

        service.list(5L, "", 0, 20);

        verify(db).list(contains("JOIN designation d ON d.designation_id = ec.designation_id"),
                eq(5L), any(), any(), eq(20), eq(0L));
    }

    @Test
    void shouldSaveOverrideAndAuditValidDraftReviewerAssignment() {
        Db db = mock(Db.class);
        CurrentUser currentUser = mock(CurrentUser.class);
        AuditLog audit = mock(AuditLog.class);
        when(db.find(contains("FROM performance_cycle"), eq(5L)))
                .thenReturn(Optional.of(new Row(Map.of("cycle_id", 5L, "status", "DRAFT"))));
        when(db.count("SELECT COUNT(*) AS n FROM employee WHERE employee_id = ? AND employment_status = 'ACTIVE'",
                21L)).thenReturn(1L);
        when(db.count("SELECT COUNT(*) AS n FROM employee WHERE employee_id = ? AND employment_status = 'ACTIVE'",
                22L)).thenReturn(1L);
        when(db.count("SELECT COUNT(*) AS n FROM employee WHERE employee_id = ? AND employment_status = 'ACTIVE'",
                23L)).thenReturn(1L);
        when(db.count(contains("designation_code = 'DIRECTOR'"), eq(23L))).thenReturn(1L);
        when(db.count(contains("FROM employee WHERE employee_id = ?"), eq(20L))).thenReturn(1L);
        when(currentUser.userId()).thenReturn(9L);
        ReviewerService service = new ReviewerService(
                db, currentUser, mock(NotificationService.class), audit,
                Clock.fixed(Instant.parse("2026-12-28T12:00:00Z"), ZoneOffset.UTC));

        service.assign(5L, 20L, 21L, 22L, 23L, "Coverage change");

        verify(db).update(contains("INSERT INTO cycle_reviewer_override"), eq(5L), eq(20L),
                eq(21L), eq(22L), eq(23L), eq("Coverage change"), eq(9L),
                eq(21L), eq(22L), eq(23L), eq("Coverage change"), any(), eq(9L));
        verify(audit).record("CYCLE", 5L, "REVIEWERS", 9L,
                "employee 20 reviewers [21, 22, 23]: Coverage change");
    }

    @Test
    void shouldRejectDuplicateReviewerAssignmentsBeforeWriting() {
        Db db = mock(Db.class);
        when(db.find(contains("FROM performance_cycle"), eq(5L)))
                .thenReturn(Optional.of(new Row(Map.of("cycle_id", 5L, "status", "DRAFT"))));
        ReviewerService service = new ReviewerService(
                db, mock(CurrentUser.class), mock(NotificationService.class), mock(AuditLog.class),
                Clock.systemUTC());

        assertThatThrownBy(() -> service.assign(5L, 20L, 21L, 21L, 23L, null))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("three different people");

        verify(db, never()).update(contains("cycle_reviewer_override"), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void shouldRejectANonCeoL3ReviewerBeforeWriting() {
        Db db = mock(Db.class);
        when(db.find(contains("FROM performance_cycle"), eq(5L)))
                .thenReturn(Optional.of(new Row(Map.of("cycle_id", 5L, "status", "DRAFT"))));
        when(db.count("SELECT COUNT(*) AS n FROM employee WHERE employee_id = ? AND employment_status = 'ACTIVE'",
                21L)).thenReturn(1L);
        when(db.count("SELECT COUNT(*) AS n FROM employee WHERE employee_id = ? AND employment_status = 'ACTIVE'",
                22L)).thenReturn(1L);
        when(db.count("SELECT COUNT(*) AS n FROM employee WHERE employee_id = ? AND employment_status = 'ACTIVE'",
                23L)).thenReturn(1L);
        when(db.count(contains("designation_code = 'DIRECTOR'"), eq(23L))).thenReturn(0L);
        ReviewerService service = new ReviewerService(
                db, mock(CurrentUser.class), mock(NotificationService.class), mock(AuditLog.class),
                Clock.systemUTC());

        assertThatThrownBy(() -> service.assign(5L, 20L, 21L, 22L, 23L, null))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("The L3 reviewer must be the CEO");

        verify(db, never()).update(contains("cycle_reviewer_override"), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void shouldRejectTheCeoAsAnAppraisalSubject() {
        Db db = mock(Db.class);
        when(db.find(contains("FROM performance_cycle"), eq(5L)))
                .thenReturn(Optional.of(new Row(Map.of("cycle_id", 5L, "status", "DRAFT"))));
        when(db.count(contains("employee_id = ? AND d.designation_code = 'DIRECTOR'"), eq(20L)))
                .thenReturn(1L);
        ReviewerService service = new ReviewerService(
                db, mock(CurrentUser.class), mock(NotificationService.class), mock(AuditLog.class),
                Clock.systemUTC());

        assertThatThrownBy(() -> service.assign(5L, 20L, 21L, 22L, 23L, null))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("The CEO does not receive an appraisal");

        verify(db, never()).update(contains("cycle_reviewer_override"), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void shouldRejectTheCeoAsAnL1OrL2Reviewer() {
        Db db = mock(Db.class);
        when(db.find(contains("FROM performance_cycle"), eq(5L)))
                .thenReturn(Optional.of(new Row(Map.of("cycle_id", 5L, "status", "DRAFT"))));
        when(db.count(contains("employee_id IN (?, ?) AND d.designation_code = 'DIRECTOR'"), eq(21L), eq(22L)))
                .thenReturn(1L);
        ReviewerService service = new ReviewerService(
                db, mock(CurrentUser.class), mock(NotificationService.class), mock(AuditLog.class),
                Clock.systemUTC());

        assertThatThrownBy(() -> service.assign(5L, 20L, 21L, 22L, 23L, null))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("The CEO can only be assigned as the L3 reviewer");

        verify(db, never()).update(contains("cycle_reviewer_override"), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void shouldRejectImportWhenAnyEmployeeCodeCannotBeResolved() {
        Db db = mock(Db.class);
        when(db.find(contains("FROM performance_cycle"), eq(5L)))
                .thenReturn(Optional.of(new Row(Map.of("cycle_id", 5L, "status", "DRAFT"))));
        when(db.list(contains("SELECT employee_id, employee_code FROM employee")))
                .thenReturn(List.of(new Row(Map.of("employee_id", 20L, "employee_code", "E020"))));
        ReviewerService service = new ReviewerService(
                db, mock(CurrentUser.class), mock(NotificationService.class), mock(AuditLog.class),
                Clock.systemUTC());

        assertThatThrownBy(() -> service.importRows(5L,
                List.of(new ReviewerService.CodeRow("E020", "E021", "UNKNOWN", "E023"))))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Row 2: unknown or missing employee code");

        verify(db, never()).update(contains("cycle_reviewer_override"), org.mockito.ArgumentMatchers.any());
    }
}
