package com.pms.performance_management_system.appraisal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pms.performance_management_system.common.Db.Db;
import com.pms.performance_management_system.common.Db.Row;
import com.pms.performance_management_system.common.audit.AuditLog;
import com.pms.performance_management_system.common.security.CurrentUser;
import com.pms.performance_management_system.kpi_management.service.KpiLibraryService;
import com.pms.performance_management_system.notification.NotificationService;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class KpiRequestAuditTest {

    @Test
    void recordsTheCreatorAndReasonWhenAnExtraKpiIsRequested() {
        Db db = mock(Db.class);
        EmployeeCycles employeeCycles = mock(EmployeeCycles.class);
        CurrentUser currentUser = mock(CurrentUser.class);
        AuditLog audit = mock(AuditLog.class);
        KpiRequestService service = new KpiRequestService(
                db,
                employeeCycles,
                currentUser,
                mock(NotificationService.class),
                audit,
                Clock.systemUTC(),
                mock(KpiLibraryService.class)
        );
        Row employeeCycle = new Row(Map.of(
                "employee_id", 4L,
                "cycle_id", 8L,
                "l1_reviewer_id", 12L,
                "employee_name", "Alex Employee",
                "cycle_status", "LAUNCHED",
                "progress_status", "NOT_STARTED",
                "goal_setting_end", LocalDate.now().plusDays(5),
                "category_weightage", BigDecimal.valueOf(25)
        ));
        when(employeeCycles.lock(21L)).thenReturn(employeeCycle);
        when(employeeCycles.get(21L)).thenReturn(employeeCycle);
        when(currentUser.employeeId()).thenReturn(4L);
        when(currentUser.userId()).thenReturn(6L);
        when(db.list(anyString(), any(Object[].class))).thenReturn(List.of(new Row(Map.of(
                "kpi_id", 31L,
                "category_name", "Delivery",
                "kpi_name", "Quality"
        ))));
        when(db.count(anyString(), any(Object[].class))).thenReturn(0L);
        when(db.insert(anyString(), any(Object[].class))).thenReturn(45L);

        service.create(21L, 31L, "  Improve quality  ");

        verify(audit).record("KPI_REQUEST", 45L, "CREATE", 6L, "Improve quality");
    }

    @Test
    void optionsIncludeDepartmentKpisAndMarkUnweightedCategories() {
        Db db = mock(Db.class);
        EmployeeCycles employeeCycles = mock(EmployeeCycles.class);
        CurrentUser currentUser = mock(CurrentUser.class);
        KpiRequestService service = new KpiRequestService(
                db, employeeCycles, currentUser, mock(NotificationService.class), mock(AuditLog.class),
                Clock.systemUTC(), mock(KpiLibraryService.class)
        );
        when(employeeCycles.get(21L)).thenReturn(new Row(Map.of("employee_id", 4L)));
        when(currentUser.employeeId()).thenReturn(4L);
        when(db.list(anyString(), any(Object[].class))).thenReturn(List.of(
                new Row(Map.of(
                        "kpi_id", 31L,
                        "category_name", "Delivery",
                        "kpi_name", "Quality",
                        "category_weightage", BigDecimal.valueOf(40)
                )),
                new Row(Map.of(
                        "kpi_id", 32L,
                        "category_name", "Learning",
                        "kpi_name", "Certification",
                        "category_weightage", BigDecimal.ZERO
                ))
        ));

        var options = service.options(21L);

        assertThat(options).extracting(KpiRequestService.Option::kpiId).containsExactly(31L, 32L);
        assertThat(options.get(0).categoryWeightage()).isEqualByComparingTo("40");
        assertThat(options.get(1).categoryWeightage()).isEqualByComparingTo("0");
        verify(db).list(contains("c.department_id = ec.department_id"), eq(21L), eq(21L));
    }

    @Test
    void approvalSnapshotsZeroWeightWhenTheDepartmentCategoryIsNotInTheCycle() {
        Db db = mock(Db.class);
        EmployeeCycles employeeCycles = mock(EmployeeCycles.class);
        CurrentUser currentUser = mock(CurrentUser.class);
        KpiRequestService service = new KpiRequestService(
                db, employeeCycles, currentUser, mock(NotificationService.class), mock(AuditLog.class),
                Clock.systemUTC(), mock(KpiLibraryService.class)
        );
        Row employeeCycle = new Row(Map.of(
                "employee_cycle_id", 21L,
                "employee_id", 4L,
                "cycle_id", 8L,
                "l1_reviewer_id", 12L,
                "employee_name", "Alex Employee",
                "cycle_name", "Midyear",
                "cycle_status", "LAUNCHED",
                "progress_status", "NOT_STARTED",
                "goal_setting_end", LocalDate.now().plusDays(5)
        ));
        Row request = new Row(Map.of(
                "employee_cycle_id", 21L,
                "kpi_id", 32L,
                "status", "PENDING",
                "request_type", "EXISTING"
        ));
        when(db.find(contains("SELECT employee_cycle_id FROM kpi_request"), eq(45L)))
                .thenReturn(Optional.of(new Row(Map.of("employee_cycle_id", 21L))));
        when(db.find(contains("SELECT * FROM kpi_request"), eq(45L))).thenReturn(Optional.of(request));
        when(employeeCycles.lock(21L)).thenReturn(employeeCycle);
        when(currentUser.employeeId()).thenReturn(12L);
        when(currentUser.userId()).thenReturn(6L);
        when(db.update(contains("INSERT INTO employee_cycle_kpi"), any(Object[].class))).thenReturn(1);

        service.decide(45L, true, "Approved for tracking");

        verify(db).update(
                contains("COALESCE(snapshot.category_weightage, 0)"),
                eq(6L), eq(21L), eq(21L), eq(32L)
        );
    }

    @Test
    void existingReviewerQueueRemainsLimitedToExistingKpiRequests() {
        Db db = mock(Db.class);
        CurrentUser currentUser = mock(CurrentUser.class);
        when(currentUser.employeeId()).thenReturn(12L);
        KpiRequestService service = new KpiRequestService(
                db, mock(EmployeeCycles.class), currentUser, mock(NotificationService.class),
                mock(AuditLog.class), Clock.systemUTC(), mock(KpiLibraryService.class));

        service.pending();

        verify(db).list(contains("q.request_type = 'EXISTING'"), eq(12L));
    }
}
