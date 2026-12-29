package com.pms.performance_management_system.appraisal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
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
import com.pms.performance_management_system.common.exception_handling.ResourceNotFoundException;
import com.pms.performance_management_system.common.security.CurrentUser;
import com.pms.performance_management_system.kpi_management.dto.ItemResponse;
import com.pms.performance_management_system.kpi_management.service.KpiLibraryService;
import com.pms.performance_management_system.notification.NotificationService;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class CustomKpiRequestServiceTest {

    private static final Clock CLOCK =
            Clock.fixed(Instant.parse("2026-12-29T12:00:00Z"), ZoneOffset.UTC);

    @Test
    void allowsMultipleDistinctCustomRequestsInOneCycle() {
        Db db = mock(Db.class);
        EmployeeCycles employeeCycles = mock(EmployeeCycles.class);
        CurrentUser currentUser = mock(CurrentUser.class);
        when(employeeCycles.lock(21L)).thenReturn(employeeCycle());
        when(currentUser.employeeId()).thenReturn(4L);
        when(currentUser.userId()).thenReturn(9L);
        when(db.list(contains("request_type = 'CUSTOM' AND status = 'PENDING'"), eq(21L)))
                .thenReturn(List.of());
        when(db.insert(anyString(), any(Object[].class))).thenReturn(51L, 52L);
        KpiRequestService service = service(db, employeeCycles, currentUser, mock(KpiLibraryService.class));

        long first = service.submitCustom(21L, submission("Automated test coverage"));
        long second = service.submitCustom(21L, submission("Incident response time"));

        assertThat(List.of(first, second)).containsExactly(51L, 52L);
        verify(db, org.mockito.Mockito.times(2)).insert(
                contains("request_type, proposed_name"), any(Object[].class));
    }

    @Test
    void rejectsNormalizedDuplicatePendingNameForSameCycle() {
        Db db = mock(Db.class);
        EmployeeCycles employeeCycles = mock(EmployeeCycles.class);
        CurrentUser currentUser = mock(CurrentUser.class);
        when(employeeCycles.lock(21L)).thenReturn(employeeCycle());
        when(currentUser.employeeId()).thenReturn(4L);
        when(db.list(contains("request_type = 'CUSTOM' AND status = 'PENDING'"), eq(21L)))
                .thenReturn(List.of(new Row(Map.of("proposed_name", "Offsite-Delivery KPI"))));
        KpiRequestService service = service(db, employeeCycles, currentUser, mock(KpiLibraryService.class));

        assertThatThrownBy(() -> service.submitCustom(21L, submission(" offsite delivery kpi ")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("substantially identical");

        verify(db, never()).insert(anyString(), any(Object[].class));
    }

    @Test
    void enforcesOwnerAndGoalSettingWindowOnSubmission() {
        Db db = mock(Db.class);
        EmployeeCycles employeeCycles = mock(EmployeeCycles.class);
        CurrentUser currentUser = mock(CurrentUser.class);
        when(employeeCycles.lock(21L)).thenReturn(employeeCycle());
        when(currentUser.employeeId()).thenReturn(99L);
        KpiRequestService service = service(db, employeeCycles, currentUser, mock(KpiLibraryService.class));

        assertThatThrownBy(() -> service.submitCustom(21L, submission("Test KPI")))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(db, never()).insert(anyString(), any(Object[].class));

        when(currentUser.employeeId()).thenReturn(4L);
        when(employeeCycles.lock(22L)).thenReturn(employeeCycle(
                LocalDate.of(2026, 12, 28), LocalDate.of(2027, 1, 10)));
        assertThatThrownBy(() -> service.submitCustom(22L, submission("Test KPI")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("goal-setting window is closed");
    }

    @Test
    void approvalReusesAnEquivalentKpiAndSnapshotsItForTheRequestingCycle() {
        Db db = mock(Db.class);
        EmployeeCycles employeeCycles = mock(EmployeeCycles.class);
        CurrentUser currentUser = mock(CurrentUser.class);
        AuditLog audit = mock(AuditLog.class);
        KpiLibraryService kpiLibrary = mock(KpiLibraryService.class);
        when(db.find(contains("request_type = 'CUSTOM'"), eq(61L)))
                .thenReturn(Optional.of(new Row(Map.of("employee_cycle_id", 21L))));
        when(employeeCycles.lock(21L)).thenReturn(employeeCycle());
        when(db.find(contains("SELECT * FROM kpi_request"), eq(61L)))
                .thenReturn(Optional.of(customRequestRow()));
        when(currentUser.userId()).thenReturn(9L);
        when(db.find(contains("FROM department"), eq(7L)))
                .thenReturn(Optional.of(new Row(Map.of("department_id", 7L))));
        when(db.find(contains("FROM kpi_category"), eq(31L), eq(7L)))
                .thenReturn(Optional.of(new Row(Map.of("category_id", 31L, "category_name", "Delivery"))));
        when(db.list(contains("FROM kpi k"), eq(7L))).thenReturn(List.of(new Row(Map.of(
                "kpi_id", 88L,
                "category_id", 31L,
                "kpi_name", "On-Time Delivery",
                "kpi_active", true,
                "category_name", "Delivery",
                "category_active", true
        ))));
        when(db.count(contains("FROM employee_cycle_kpi"), eq(21L), eq(88L))).thenReturn(0L);
        when(db.update(contains("INSERT INTO employee_cycle_kpi"), any(Object[].class))).thenReturn(1);
        when(db.update(contains("UPDATE kpi_request"), any(Object[].class))).thenReturn(1);
        KpiRequestService service = service(db, employeeCycles, currentUser, kpiLibrary, audit);

        service.decideCustom(61L, true, 31L, "Approved for this cycle");

        verify(kpiLibrary, never()).createKpi(any(), any());
        verify(db).update(contains("target_description_snapshot"), eq(21L), eq("Meet 95% on time"),
                eq(21L), eq(21L), eq(9L), eq(88L), eq(7L));
        verify(db).update(contains("UPDATE kpi_request"), eq("APPROVED"), eq(88L), eq(9L),
                any(), eq("Approved for this cycle"), any(), eq(9L), eq(61L));
        verify(audit).record("KPI_REQUEST", 61L, "APPROVE_CUSTOM", 9L, "Approved for this cycle");
    }

    @Test
    void approvalCreatesMissingKpiAndRejectStoresReviewComment() {
        Db db = mock(Db.class);
        EmployeeCycles employeeCycles = mock(EmployeeCycles.class);
        CurrentUser currentUser = mock(CurrentUser.class);
        AuditLog audit = mock(AuditLog.class);
        KpiLibraryService kpiLibrary = mock(KpiLibraryService.class);
        when(db.find(contains("request_type = 'CUSTOM'"), eq(61L)))
                .thenReturn(Optional.of(new Row(Map.of("employee_cycle_id", 21L))));
        when(employeeCycles.lock(21L)).thenReturn(employeeCycle());
        when(db.find(contains("SELECT * FROM kpi_request"), eq(61L)))
                .thenReturn(Optional.of(customRequestRow()));
        when(currentUser.userId()).thenReturn(9L);
        when(db.find(contains("FROM department"), eq(7L)))
                .thenReturn(Optional.of(new Row(Map.of("department_id", 7L))));
        when(db.find(contains("FROM kpi_category"), eq(31L), eq(7L)))
                .thenReturn(Optional.of(new Row(Map.of("category_id", 31L, "category_name", "Delivery"))));
        when(db.list(contains("FROM kpi k"), eq(7L))).thenReturn(List.of());
        when(kpiLibrary.createKpi(eq(31L), any())).thenReturn(
                new ItemResponse(89L, 31L, "On-Time Delivery", "Deliver on schedule", true, 0L));
        when(db.count(contains("FROM employee_cycle_kpi"), eq(21L), eq(89L))).thenReturn(0L);
        when(db.update(contains("INSERT INTO employee_cycle_kpi"), any(Object[].class))).thenReturn(1);
        when(db.update(contains("UPDATE kpi_request"), any(Object[].class))).thenReturn(1);
        KpiRequestService service = service(db, employeeCycles, currentUser, kpiLibrary, audit);

        service.decideCustom(61L, true, 31L, "Approved");

        verify(kpiLibrary).createKpi(eq(31L), any());
        verify(db).update(contains("UPDATE kpi_request"), eq("APPROVED"), eq(89L), eq(9L),
                any(), eq("Approved"), any(), eq(9L), eq(61L));

        when(db.find(contains("request_type = 'CUSTOM'"), eq(62L)))
                .thenReturn(Optional.of(new Row(Map.of("employee_cycle_id", 21L))));
        when(db.find(contains("SELECT * FROM kpi_request"), eq(62L)))
                .thenReturn(Optional.of(customRequestRow()));
        service.decideCustom(62L, false, null, "Not measurable this cycle");

        verify(db).update(contains("UPDATE kpi_request"), eq("REJECTED"), eq(null), eq(9L),
                any(), eq("Not measurable this cycle"), any(), eq(9L), eq(62L));
        verify(audit).record("KPI_REQUEST", 62L, "REJECT_CUSTOM", 9L, "Not measurable this cycle");
    }

    private static KpiRequestService service(
            Db db, EmployeeCycles employeeCycles, CurrentUser currentUser, KpiLibraryService kpiLibrary) {
        return service(db, employeeCycles, currentUser, kpiLibrary, mock(AuditLog.class));
    }

    private static KpiRequestService service(
            Db db, EmployeeCycles employeeCycles, CurrentUser currentUser,
            KpiLibraryService kpiLibrary, AuditLog audit) {
        return new KpiRequestService(db, employeeCycles, currentUser,
                mock(NotificationService.class), audit, CLOCK, kpiLibrary);
    }

    private static KpiRequestService.CustomSubmission submission(String name) {
        return new KpiRequestService.CustomSubmission(
                name, "Description of the outcome", "Delivery", "Meet 95% on time", "Needed for the role");
    }

    private static Row employeeCycle() {
        return employeeCycle(LocalDate.of(2027, 1, 2), LocalDate.of(2027, 1, 10));
    }

    private static Row employeeCycle(LocalDate goalSettingEnd, LocalDate selfReviewEnd) {
        return new Row(Map.of(
                "employee_cycle_id", 21L,
                "employee_id", 4L,
                "cycle_id", 8L,
                "department_id", 7L,
                "employee_name", "Alex Employee",
                "cycle_status", "LAUNCHED",
                "progress_status", "NOT_STARTED",
                "goal_setting_end", goalSettingEnd,
                "self_review_end", selfReviewEnd,
                "l1_reviewer_id", 12L
        ));
    }

    private static Row customRequestRow() {
        return new Row(Map.of(
                "proposed_name", "On-Time Delivery",
                "proposed_description", "Deliver on schedule",
                "measurement_criteria", "Meet 95% on time",
                "employee_cycle_id", 21L,
                "status", "PENDING"
        ));
    }
}
