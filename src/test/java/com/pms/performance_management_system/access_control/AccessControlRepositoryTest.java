package com.pms.performance_management_system.access_control;

import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pms.performance_management_system.access_control.repository.AccessControlRepository;
import com.pms.performance_management_system.common.Db.Db;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class AccessControlRepositoryTest {

    private final Db db = mock(Db.class);
    private final AccessControlRepository repository = new AccessControlRepository(db);

    @Test
    void locksRoleResourcePermissionEmployeeAndRoleCodeRowsWhenRequested() {
        when(db.find(contains("FOR UPDATE"), eq(1L))).thenReturn(Optional.empty());
        when(db.find(contains("FOR UPDATE"), eq("HR_ADMIN"))).thenReturn(Optional.empty());

        repository.role(1L, true);
        repository.resource(1L, true);
        repository.permission(1L, true);
        repository.employee(1L, true);
        repository.activeRoleByCode("HR_ADMIN", true);

        verify(db).find(contains("role_master WHERE role_id = ? FOR UPDATE"), eq(1L));
        verify(db).find(contains("resource_master WHERE resource_id = ? FOR UPDATE"), eq(1L));
        verify(db).find(contains("permission_master WHERE permission_id = ? FOR UPDATE"), eq(1L));
        verify(db).find(contains("employee WHERE employee_id = ? FOR UPDATE"), eq(1L));
        verify(db).find(contains("FOR UPDATE"), eq("HR_ADMIN"));
    }

    @Test
    void readsThoseRowsWithoutLockingWhenNotRequested() {
        when(db.find(contains("role_master WHERE role_id = ?"), eq(1L))).thenReturn(Optional.empty());
        when(db.find(contains("resource_master WHERE resource_id = ?"), eq(1L))).thenReturn(Optional.empty());
        when(db.find(contains("permission_master WHERE permission_id = ?"), eq(1L))).thenReturn(Optional.empty());
        when(db.find(contains("employee WHERE employee_id = ?"), eq(1L))).thenReturn(Optional.empty());
        when(db.find(contains("role_code = ? AND is_active = TRUE"), eq("EMPLOYEE")))
                .thenReturn(Optional.empty());

        repository.role(1L, false);
        repository.resource(1L, false);
        repository.permission(1L, false);
        repository.employee(1L, false);
        repository.activeRoleByCode("EMPLOYEE", false);

        verify(db).find(contains("role_master WHERE role_id = ?"), eq(1L));
        verify(db).find(contains("resource_master WHERE resource_id = ?"), eq(1L));
        verify(db).find(contains("permission_master WHERE permission_id = ?"), eq(1L));
        verify(db).find(contains("employee WHERE employee_id = ?"), eq(1L));
        verify(db).find(contains("role_code = ? AND is_active = TRUE"), eq("EMPLOYEE"));
    }
}
