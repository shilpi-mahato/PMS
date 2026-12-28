
package com.pms.performance_management_system.kpi_management.controller;

import com.pms.performance_management_system.kpi_management.dto.DepartmentOption;
import com.pms.performance_management_system.kpi_management.dto.ItemRequest;
import com.pms.performance_management_system.kpi_management.dto.ItemResponse;
import com.pms.performance_management_system.kpi_management.dto.PageResponse;
import com.pms.performance_management_system.kpi_management.service.KpiLibraryService;

import jakarta.validation.Valid;

import java.util.List;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class KpiLibraryController {

    private static final String VIEW =
            "hasAuthority('KPI_LIBRARY:VIEW')";

    private static final String CREATE =
            "hasAuthority('KPI_LIBRARY:CREATE')";

    private static final String EDIT =
            "hasAuthority('KPI_LIBRARY:EDIT')";

    private static final String DELETE =
            "hasAuthority('KPI_LIBRARY:DELETE')";

    private final KpiLibraryService service;

    // -------------------- DEPARTMENTS --------------------

    @GetMapping("/departments")
    @PreAuthorize(VIEW)
    public List<DepartmentOption> departments() {
        return service.departments();
    }

    // -------------------- KPI CATEGORIES --------------------

    @GetMapping("/departments/{id}/categories")
    @PreAuthorize(VIEW)
    public PageResponse<ItemResponse> categories(
            @PathVariable("id") Long departmentId,
            @RequestParam(defaultValue = "") String q,
            @RequestParam(required = false) Boolean active,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        return service.categories(departmentId, q, active, page, size);
    }

    @PostMapping("/departments/{id}/categories")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(CREATE)
    public ItemResponse createCategory(
            @PathVariable("id") Long departmentId,
            @Valid @RequestBody ItemRequest request) {

        return service.createCategory(departmentId, request);
    }

    @PutMapping("/categories/{id}")
    @PreAuthorize(EDIT)
    public ItemResponse updateCategory(
            @PathVariable("id") Long categoryId,
            @Valid @RequestBody ItemRequest request) {

        return service.updateCategory(categoryId, request);
    }

    @DeleteMapping("/categories/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize(DELETE)
    public void deactivateCategory(
            @PathVariable("id") Long categoryId) {

        service.setCategoryActive(categoryId, false);
    }

    @PatchMapping("/categories/{id}/reactivate")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize(EDIT)
    public void reactivateCategory(
            @PathVariable("id") Long categoryId) {

        service.setCategoryActive(categoryId, true);
    }

    // -------------------- KPIs --------------------

    @GetMapping("/categories/{id}/kpis")
    @PreAuthorize(VIEW)
    public PageResponse<ItemResponse> kpis(
            @PathVariable("id") Long categoryId,
            @RequestParam(defaultValue = "") String q,
            @RequestParam(required = false) Boolean active,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        return service.kpis(categoryId, q, active, page, size);
    }

    @PostMapping("/categories/{id}/kpis")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(CREATE)
    public ItemResponse createKpi(
            @PathVariable("id") Long categoryId,
            @Valid @RequestBody ItemRequest request) {

        return service.createKpi(categoryId, request);
    }

    @PutMapping("/kpis/{id}")
    @PreAuthorize(EDIT)
    public ItemResponse updateKpi(
            @PathVariable("id") Long kpiId,
            @Valid @RequestBody ItemRequest request) {

        return service.updateKpi(kpiId, request);
    }

    @DeleteMapping("/kpis/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize(DELETE)
    public void deactivateKpi(
            @PathVariable("id") Long kpiId) {

        service.setKpiActive(kpiId, false);
    }

    @PatchMapping("/kpis/{id}/reactivate")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize(EDIT)
    public void reactivateKpi(
            @PathVariable("id") Long kpiId) {

        service.setKpiActive(kpiId, true);
    }
}
