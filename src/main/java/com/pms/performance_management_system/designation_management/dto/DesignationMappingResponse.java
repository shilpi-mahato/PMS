package com.pms.performance_management_system.designation_management.dto;

import java.math.BigDecimal;
import java.util.List;

public record DesignationMappingResponse(
        Long designationId,
        Long departmentId,
        List<CategoryMapping> categories,
        Long version
) {

    public DesignationMappingResponse(Long designationId, Long departmentId, List<CategoryMapping> categories) {
        this(designationId, departmentId, categories, null);
    }

    public record CategoryMapping(
            Long categoryId,
            BigDecimal weightage,
            List<KpiMapping> kpis
    ) {
    }

    public record KpiMapping(
            Long kpiId,
            String targetDescription
    ) {
    }
}