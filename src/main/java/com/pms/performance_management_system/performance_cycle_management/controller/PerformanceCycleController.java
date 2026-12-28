
package com.pms.performance_management_system.performance_cycle_management.controller;

import com.pms.performance_management_system.kpi_management.dto.PageResponse;
import com.pms.performance_management_system.performance_cycle_management.dto.CycleRequest;
import com.pms.performance_management_system.performance_cycle_management.dto.CycleResponse;
import com.pms.performance_management_system.performance_cycle_management.entity.CycleStatus;
import com.pms.performance_management_system.performance_cycle_management.service.PerformanceCycleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/cycles")
@RequiredArgsConstructor
public class PerformanceCycleController {

    private final PerformanceCycleService service;

    @GetMapping
    @PreAuthorize("hasAuthority('CYCLES:VIEW')")
    public PageResponse<CycleResponse> list(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(required = false) CycleStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return service.list(q, status, page, size);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('CYCLES:VIEW')")
    public CycleResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('CYCLES:CREATE')")
    public CycleResponse create(@Valid @RequestBody CycleRequest request) {
        return service.create(request);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('CYCLES:EDIT')")
    public CycleResponse update(
            @PathVariable Long id,
            @Valid @RequestBody CycleRequest request
    ) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('CYCLES:DELETE')")
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
