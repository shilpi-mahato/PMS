package com.pms.performance_management_system.designation_management.controller;

import com.pms.performance_management_system.designation_management.dto.DesignationMappingRequest;
import com.pms.performance_management_system.designation_management.dto.DesignationMappingResponse;
import com.pms.performance_management_system.designation_management.service.DesignationMappingService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/designations/{designationId}/kpi-mapping")
@RequiredArgsConstructor
@Validated
public class DesignationMappingController {

    private final DesignationMappingService service;

    @GetMapping
    @PreAuthorize("hasAuthority('DESIGNATION_MAPPING:VIEW')")
    public DesignationMappingResponse getMapping(
            @PathVariable @Positive Long designationId
    ) {
        return service.getMapping(designationId);
    }

    @PutMapping
    @PreAuthorize("hasAuthority('DESIGNATION_MAPPING:EDIT')")
    public DesignationMappingResponse replaceMapping(
            @PathVariable @Positive Long designationId,
            @Valid @RequestBody DesignationMappingRequest request
    ) {
        return service.replaceMapping(designationId, request);
    }
}