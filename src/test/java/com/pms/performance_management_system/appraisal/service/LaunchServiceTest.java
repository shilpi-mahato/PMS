package com.pms.performance_management_system.appraisal.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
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
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class LaunchServiceTest {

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
