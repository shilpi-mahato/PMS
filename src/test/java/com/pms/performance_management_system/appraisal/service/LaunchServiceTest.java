package com.pms.performance_management_system.appraisal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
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
        when(db.find(contains("FOR UPDATE"), eq(12L)))
                .thenReturn(Optional.of(new Row(Map.of("status", "LAUNCHED"))));

        assertThatThrownBy(() -> service.launch(12L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Only a draft cycle");

        verify(db).find("SELECT * FROM performance_cycle WHERE cycle_id = ? FOR UPDATE", 12L);
        verifyNoMoreInteractions(db);
    }
}
