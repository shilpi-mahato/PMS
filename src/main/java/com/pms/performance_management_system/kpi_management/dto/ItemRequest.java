package com.pms.performance_management_system.kpi_management.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ItemRequest(@NotBlank @Size(max = 100) String name,
                          @Size(max = 500) String description,
                          Long version) {
}
