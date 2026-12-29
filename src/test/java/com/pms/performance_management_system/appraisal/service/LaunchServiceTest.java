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
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import com.pms.performance_management_system.common.Db.Db;
import com.pms.performance_management_system.common.Db.Row;
import com.pms.performance_management_system.common.audit.AuditLog;
import com.pms.performance_management_system.common.exception_handling.BusinessRuleException;
import com.pms.performance_management_system.common.security.CurrentUser;
import com.pms.performance_management_system.notification.NotificationService;
import java.time.Clock;
import java.time.LocalDate;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class LaunchServiceTest {

    @Test
    void requiresTheCeoAsL3ReviewerForLaunch() {
        LaunchService.Person employee = new LaunchService.Person(
                20L, "E020", "Employee", 1L, 1L, 21L, 22L, 23L);
        Map<Long, Boolean> active = Map.of(21L, true, 22L, true, 23L, true);

        assertThat(LaunchService.reviewerProblem(employee, active, Set.of(24L)))
                .isEqualTo("The L3 reviewer must be the CEO");
        assertThat(LaunchService.reviewerProblem(employee, active, Set.of(23L))).isNull();
        assertThat(LaunchService.reviewerProblem(employee, active, Set.of(21L, 23L)))
                .isEqualTo("The CEO can only be assigned as the L3 reviewer");
    }

    @Test
    void previewExcludesTheDirectorFromAppraisalSubjects() {
        Db db = mock(Db.class);
        when(db.find(contains("FROM performance_cycle"), eq(12L)))
                .thenReturn(Optional.of(new Row(Map.of(
                        "cycle_id", 12L,
                        "review_period_end", LocalDate.of(2027, 3, 31)
                ))));
        when(db.list(contains("FROM employee e"), any(Object[].class))).thenReturn(java.util.List.of());
        when(db.list(contains("SELECT e.employee_id, e.employment_status"), any(Object[].class)))
                .thenReturn(java.util.List.of());
        LaunchService service = new LaunchService(
                db, mock(CurrentUser.class), mock(NotificationService.class), mock(AuditLog.class),
                Clock.systemUTC());

        service.preview(12L);

        verify(db).list(contains("d.designation_code <> 'DIRECTOR'"), any(Object[].class));
    }

    @Test
    void rejectsASecondLaunchAfterLockingTheCycleRow() {
        Db db = mock(Db.class);
        LaunchService service = new LaunchService(
                db,
                mock(CurrentUser.class),
                mock(NotificationService.class),
                mock(AuditLog.class),
                Clock.systemUTC()
        );
        when(db.list(contains("ORDER BY cycle_id FOR UPDATE"), any(Object[].class)))
                .thenReturn(java.util.List.of());
        when(db.find(contains("FROM performance_cycle"), eq(12L)))
                .thenReturn(Optional.of(new Row(Map.of("status", "LAUNCHED"))));

        assertThatThrownBy(() -> service.launch(12L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Only a draft cycle");

        verify(db).list(contains("ORDER BY cycle_id FOR UPDATE"), any(Object[].class));
        verify(db).find("SELECT * FROM performance_cycle WHERE cycle_id = ?", 12L);
        verifyNoMoreInteractions(db);
    }

    @Test
    void revalidatesTheCompleteScheduleAtLaunch() {
        Db db = mock(Db.class);
        LaunchService service = new LaunchService(
                db, mock(CurrentUser.class), mock(NotificationService.class), mock(AuditLog.class),
                Clock.systemUTC());
        when(db.list(contains("ORDER BY cycle_id FOR UPDATE"), any(Object[].class)))
                .thenReturn(java.util.List.of());
        when(db.find(contains("FROM performance_cycle"), eq(12L)))
                .thenReturn(Optional.of(new Row(Map.ofEntries(
                        Map.entry("cycle_id", 12L),
                        Map.entry("status", "DRAFT"),
                        Map.entry("review_period_start", LocalDate.of(2026, 9, 1)),
                        Map.entry("review_period_end", LocalDate.of(2026, 11, 30)),
                        Map.entry("goal_setting_end", LocalDate.of(2027, 1, 5)),
                        Map.entry("self_review_end", LocalDate.of(2027, 1, 5)),
                        Map.entry("l1_review_end", LocalDate.of(2027, 1, 15)),
                        Map.entry("l2_review_end", LocalDate.of(2027, 1, 20)),
                        Map.entry("l3_review_end", LocalDate.of(2027, 1, 25))
                ))));

        assertThatThrownBy(() -> service.launch(12L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Deadlines must follow this order");

        verify(db, never()).count(anyString(), any(Object[].class));
        verify(db, never()).list(contains("FROM employee e"), any(Object[].class));
    }

    @Test
    void launchChecksForPeriodOverlapAgain() {
        Db db = mock(Db.class);
        LaunchService service = new LaunchService(
                db, mock(CurrentUser.class), mock(NotificationService.class), mock(AuditLog.class),
                Clock.systemUTC());
        when(db.list(contains("ORDER BY cycle_id FOR UPDATE"), any(Object[].class)))
                .thenReturn(java.util.List.of());
        when(db.find(contains("FROM performance_cycle"), eq(12L)))
                .thenReturn(Optional.of(new Row(Map.ofEntries(
                        Map.entry("cycle_id", 12L),
                        Map.entry("status", "DRAFT"),
                        Map.entry("review_period_start", LocalDate.of(2026, 9, 1)),
                        Map.entry("review_period_end", LocalDate.of(2026, 11, 30)),
                        Map.entry("goal_setting_end", LocalDate.of(2027, 1, 5)),
                        Map.entry("self_review_end", LocalDate.of(2027, 1, 10)),
                        Map.entry("l1_review_end", LocalDate.of(2027, 1, 15)),
                        Map.entry("l2_review_end", LocalDate.of(2027, 1, 20)),
                        Map.entry("l3_review_end", LocalDate.of(2027, 1, 25))
                ))));
        when(db.count(contains("review_period_start <= ?"), eq(12L),
                eq(LocalDate.of(2026, 11, 30)), eq(LocalDate.of(2026, 9, 1)))).thenReturn(1L);

        assertThatThrownBy(() -> service.launch(12L))
                .isInstanceOf(com.pms.performance_management_system.common.exception_handling.ConflictException.class)
                .hasMessage("The period overlaps another cycle.");

        verify(db, never()).list(contains("FROM employee e"), any(Object[].class));
    }

    @Test
    void defaultsL1ToManagerL2ToManagersManagerAndL3ToTheActiveCeo() {
        Db db = mock(Db.class);
        when(db.find(contains("FROM performance_cycle"), eq(12L)))
                .thenReturn(Optional.of(new Row(Map.of(
                        "cycle_id", 12L,
                        "review_period_end", LocalDate.of(2026, 11, 30)
                ))));
        when(db.list(contains("FROM employee e"), any(Object[].class)))
                .thenReturn(List.of(employeeWithDefaults(21L, 22L, null)));
        when(db.list(contains("SELECT e.employee_id, e.employment_status"), any(Object[].class)))
                .thenReturn(List.of(
                        employeeStatus(20L, "ACTIVE", "EMPLOYEE"),
                        employeeStatus(21L, "ACTIVE", "MANAGER"),
                        employeeStatus(22L, "ACTIVE", "MANAGER"),
                        employeeStatus(23L, "ACTIVE", "DIRECTOR")));
        when(db.list(contains("FROM designation_category dc"), any(Object[].class)))
                .thenReturn(List.of(new Row(Map.of(
                        "weightage", BigDecimal.valueOf(100),
                        "kpis", 1L
                ))));
        LaunchService service = new LaunchService(
                db, mock(CurrentUser.class), mock(NotificationService.class), mock(AuditLog.class),
                Clock.systemUTC());

        LaunchService.Plan plan = service.preview(12L);

        assertThat(plan.errors()).isEmpty();
        assertThat(plan.included()).containsExactly(new LaunchService.Person(
                20L, "E020", "Employee", 1L, 2L, 21L, 22L, 23L));
    }

    @Test
    void doesNotMoveTheCeoOutOfL2WhenTheDefaultHierarchyConflicts() {
        Db db = mock(Db.class);
        when(db.find(contains("FROM performance_cycle"), eq(12L)))
                .thenReturn(Optional.of(new Row(Map.of(
                        "cycle_id", 12L,
                        "review_period_end", LocalDate.of(2026, 11, 30)
                ))));
        when(db.list(contains("FROM employee e"), any(Object[].class)))
                .thenReturn(List.of(employeeWithDefaults(21L, 23L, null)));
        when(db.list(contains("SELECT e.employee_id, e.employment_status"), any(Object[].class)))
                .thenReturn(List.of(
                        employeeStatus(20L, "ACTIVE", "EMPLOYEE"),
                        employeeStatus(21L, "ACTIVE", "MANAGER"),
                        employeeStatus(23L, "ACTIVE", "DIRECTOR")));
        when(db.list(contains("FROM designation_category dc"), any(Object[].class)))
                .thenReturn(List.of(new Row(Map.of(
                        "weightage", BigDecimal.valueOf(100),
                        "kpis", 1L
                ))));
        LaunchService service = new LaunchService(
                db, mock(CurrentUser.class), mock(NotificationService.class), mock(AuditLog.class),
                Clock.systemUTC());

        LaunchService.Plan plan = service.preview(12L);

        assertThat(plan.included()).isEmpty();
        assertThat(plan.errors()).singleElement()
                .extracting(LaunchService.Issue::reason)
                .isEqualTo("The CEO can only be assigned as the L3 reviewer");
    }

    private static Row employeeWithDefaults(Long l1, Long l2, Long l3) {
        Map<String, Object> values = new HashMap<>();
        values.put("employee_id", 20L);
        values.put("employee_code", "E020");
        values.put("name", "Employee");
        values.put("department_id", 1L);
        values.put("designation_id", 2L);
        values.put("date_of_joining", LocalDate.of(2020, 1, 1));
        values.put("l1", l1);
        values.put("l2", l2);
        values.put("l3", l3);
        return new Row(values);
    }

    private static Row employeeStatus(long employeeId, String status, String designation) {
        return new Row(Map.of(
                "employee_id", employeeId,
                "employment_status", status,
                "designation_code", designation
        ));
    }
}
