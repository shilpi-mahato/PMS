
package com.pms.performance_management_system.performance_cycle_management.dto;

import com.pms.performance_management_system.performance_cycle_management.entity.CycleSchedule;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CycleRequest(

        @NotBlank
        @Size(max = 150)
        String name,

        @Size(max = 1000)
        String description,

        @NotNull
        @Valid
        CycleSchedule schedule,

        Long version
) {
}
