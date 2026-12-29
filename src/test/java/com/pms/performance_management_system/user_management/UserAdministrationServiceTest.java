package com.pms.performance_management_system.user_management;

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
import com.pms.performance_management_system.common.security.CurrentUser;
import com.pms.performance_management_system.user_management.service.UserAdministrationService;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

class UserAdministrationServiceTest {

    @Test
    void createsAnAccountWithForcedPasswordChangeAndAssignedRole() {
        Db db = mock(Db.class);
        PasswordEncoder passwords = mock(PasswordEncoder.class);
        CurrentUser currentUser = mock(CurrentUser.class);
        AuditLog audit = mock(AuditLog.class);
        UserAdministrationService service = new UserAdministrationService(db, passwords, currentUser, audit);
        when(db.count(contains("WHERE username"), eq("alex"))).thenReturn(0L);
        when(db.count(contains("WHERE employee_id"), eq(9L))).thenReturn(0L);
        when(db.find(contains("FROM employee"), eq(9L)))
                .thenReturn(Optional.of(new Row(Map.of("employee_id", 9L))));
        when(db.find(contains("SELECT role_id FROM role_master"), eq("EMPLOYEE")))
                .thenReturn(Optional.of(new Row(Map.of("role_id", 2L))));
        when(currentUser.userId()).thenReturn(4L);
        when(passwords.encode(anyString())).thenReturn("encoded");
        when(db.insert(anyString(), any(Object[].class))).thenReturn(81L);
        when(db.find(contains("SELECT u.user_id"), eq(81L))).thenReturn(Optional.of(new Row(Map.of(
                "user_id", 81L,
                "username", "alex",
                "employee_id", 9L,
                "employee_code", "EMP009",
                "employee_name", "Alex Employee",
                "is_enabled", true,
                "must_change_password", true,
                "role_codes", "EMPLOYEE"
        ))));

        UserAdministrationService.CreatedAccount created =
                service.create(9L, " alex ", List.of("employee"));

        assertThat(created.account().mustChangePassword()).isTrue();
        assertThat(created.account().roles()).containsExactly("EMPLOYEE");
        assertThat(created.temporaryPassword()).hasSizeGreaterThanOrEqualTo(12);
        verify(audit).record("USER", 81L, "CREATE", 4L, "employeeId=9");
        verify(db).update(contains("INSERT INTO employee_role_mapping"),
                eq(9L), eq(2L), eq(4L), eq(4L), eq(4L));
    }

    @Test
    void preventsDisablingTheLastEnabledHrAdministrator() {
        Db db = mock(Db.class);
        UserAdministrationService service = new UserAdministrationService(
                db,
                mock(PasswordEncoder.class),
                mock(CurrentUser.class),
                mock(AuditLog.class)
        );
        when(db.find(contains("FOR UPDATE"), eq(7L)))
                .thenReturn(Optional.of(new Row(Map.of("user_id", 7L, "employee_id", 11L))));
        when(db.find(contains("SELECT role_id FROM role_master"), eq("EMPLOYEE")))
                .thenReturn(Optional.of(new Row(Map.of("role_id", 2L))));
        when(db.count(contains("SELECT COUNT(*) AS n FROM employee_role_mapping"), eq(11L))).thenReturn(1L);
        when(db.find(contains("WHERE role_code = 'HR_ADMIN' FOR UPDATE")))
                .thenReturn(Optional.of(new Row(Map.of("role_id", 1L))));
        when(db.count(contains("COUNT(DISTINCT u.user_id) AS n"), eq(11L))).thenReturn(0L);

        assertThatThrownBy(() -> service.update(7L, false, List.of("EMPLOYEE")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("At least one enabled HR administrator");
        verify(db, never()).update(anyString(), any(Object[].class));
    }
}
