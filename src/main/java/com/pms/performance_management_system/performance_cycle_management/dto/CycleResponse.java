
package com.pms.performance_management_system.performance_cycle_management.dto;

import com.pms.performance_management_system.performance_cycle_management.entity.CycleSchedule;
import com.pms.performance_management_system.performance_cycle_management.entity.CycleStatus;
import com.pms.performance_management_system.performance_cycle_management.entity.PerformanceCycle;

public record CycleResponse(
        Long id,
        String name,
        String description,
        CycleSchedule schedule,
        CycleStatus status,
        Long version,
        int progressPercent,
        boolean releaseReady
) {

    public static CycleResponse from(PerformanceCycle cycle) {
        return from(cycle, 0, false);
    }

    public static CycleResponse from(PerformanceCycle cycle, int progressPercent) {
        return from(cycle, progressPercent, false);
    }

    public static CycleResponse from(PerformanceCycle cycle, int progressPercent, boolean releaseReady) {
        return new CycleResponse(
                cycle.getId(),
                cycle.getName(),
                cycle.getDescription(),
                cycle.getSchedule(),
                cycle.getStatus(),
                cycle.getVersion(),
                progressPercent,
                releaseReady
        );
    }
}
