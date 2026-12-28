package com.pms.performance_management_system.appraisal.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.pms.performance_management_system.common.Db.Db;
import com.pms.performance_management_system.common.Db.Row;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

class EmployeeCyclesTest {

    @Test
    void locksCycleBeforeEmployeeCycleWhenResolvingAnAppraisal() {
        Db db = mock(Db.class);
        EmployeeCycles employeeCycles = new EmployeeCycles(db);
        when(db.find(anyString(), any()))
                .thenReturn(Optional.of(new Row(Map.of("cycle_id", 7L))));
        when(db.list(anyString(), any())).thenReturn(List.of());

        employeeCycles.lock(13L);

        InOrder locks = inOrder(db);
        locks.verify(db).find(
                "SELECT cycle_id FROM employee_cycle WHERE employee_cycle_id = ?", 13L);
        locks.verify(db).list(
                "SELECT cycle_id FROM performance_cycle WHERE cycle_id = ? FOR SHARE", 7L);
        locks.verify(db).list(
                "SELECT employee_cycle_id FROM employee_cycle WHERE employee_cycle_id = ? FOR UPDATE", 13L);
        locks.verify(db).find(anyString(), any());
    }
}
