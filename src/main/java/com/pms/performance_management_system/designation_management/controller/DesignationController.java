package com.pms.performance_management_system.designation_management.controller;

import com.pms.performance_management_system.designation_management.dto.DesignationOption;
import com.pms.performance_management_system.designation_management.service.DesignationService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/designations")
@RequiredArgsConstructor
public class DesignationController {

    private final DesignationService designationService;

    @GetMapping
    @PreAuthorize("hasAuthority('DESIGNATION_MAPPING:VIEW')")
    public List<DesignationOption> list(@RequestParam Long departmentId) {
        return designationService.listActive(departmentId);
    }
}