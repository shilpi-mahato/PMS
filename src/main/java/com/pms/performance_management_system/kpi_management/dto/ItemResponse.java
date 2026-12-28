package com.pms.performance_management_system.kpi_management.dto;

public record ItemResponse(Long id, Long parentId, String name, String description,
                           boolean active, Long version) {
}