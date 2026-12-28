package com.pms.performance_management_system.designation_management.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;

public record DesignationMappingRequest(
        @NotEmpty List<@NotNull @Valid CategorySelection> categories,
        /* Version returned by GET; send it back to avoid overwriting another admin's change. */
        Long version
) {

    public DesignationMappingRequest(List<CategorySelection> categories) {
        this(categories, null);
    }

    public record CategorySelection(
            @NotNull @Positive Long categoryId,

            @NotNull
            @DecimalMin(value = "0.01")
            @DecimalMax("100.00")
            @Digits(integer = 3, fraction = 2)
            BigDecimal weightage,

            @NotEmpty List<@NotNull @Valid KpiSelection> kpis
    ) {
    }

    public record KpiSelection(
            @NotNull @Positive Long kpiId,
            @Size(max = 500) String targetDescription
    ) {
    }
}