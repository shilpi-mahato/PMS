package com.pms.performance_management_system.appraisal.service;

import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pms.performance_management_system.common.audit.SystemAuditorContext;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

class DeadlineJobTest {

    @Test
    void shouldRunHousekeepingThenProcessAndRemindEveryOpenCycleAsSystem() {
        DeadlineService deadlines = mock(DeadlineService.class);
        SystemAuditorContext systemContext = mock(SystemAuditorContext.class);
        when(deadlines.openEmployeeCycles()).thenReturn(List.of(12L, 13L));
        when(deadlines.goalSettingReminderEmployeeCycles()).thenReturn(List.of(14L));
        org.mockito.Mockito.doAnswer(invocation -> {
            ((Runnable) invocation.getArgument(0)).run();
            return null;
        }).when(systemContext).execute(org.mockito.ArgumentMatchers.any(Runnable.class));
        DeadlineJob job = new DeadlineJob(deadlines, systemContext);

        job.run();

        InOrder order = inOrder(deadlines);
        order.verify(deadlines).housekeeping();
        order.verify(deadlines).openEmployeeCycles();
        order.verify(deadlines).processOverdue(12L);
        order.verify(deadlines).processOverdue(13L);
        order.verify(deadlines).openEmployeeCycles();
        order.verify(deadlines).remind(12L);
        order.verify(deadlines).remind(13L);
        order.verify(deadlines).goalSettingReminderEmployeeCycles();
        order.verify(deadlines).remindGoalSetting(14L);
        verify(systemContext).execute(org.mockito.ArgumentMatchers.any(Runnable.class));
    }

    @Test
    void shouldRunHousekeepingWhenNoEmployeeCyclesAreOpen() {
        DeadlineService deadlines = mock(DeadlineService.class);
        SystemAuditorContext systemContext = mock(SystemAuditorContext.class);
        when(deadlines.openEmployeeCycles()).thenReturn(List.of());
        when(deadlines.goalSettingReminderEmployeeCycles()).thenReturn(List.of());
        org.mockito.Mockito.doAnswer(invocation -> {
            ((Runnable) invocation.getArgument(0)).run();
            return null;
        }).when(systemContext).execute(org.mockito.ArgumentMatchers.any(Runnable.class));

        new DeadlineJob(deadlines, systemContext).run();

        verify(deadlines).housekeeping();
    }
}
