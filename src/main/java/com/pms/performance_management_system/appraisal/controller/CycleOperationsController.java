package com.pms.performance_management_system.appraisal.controller;

import com.pms.performance_management_system.appraisal.domain.Stage;
import com.pms.performance_management_system.appraisal.service.CycleOperationsService;
import com.pms.performance_management_system.appraisal.service.LaunchService;
import com.pms.performance_management_system.appraisal.service.ReviewerService;
import com.pms.performance_management_system.common.utiity.Paging;
import com.pms.performance_management_system.kpi_management.dto.PageResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class CycleOperationsController {

    public record ReviewersRequest(@NotNull @Positive Long l1, @NotNull @Positive Long l2,
                                   @NotNull @Positive Long l3, @Size(max = 500) String reason) {
    }

    public record ExtendRequest(LocalDate goalSettingEnd, Map<Stage, @NotNull LocalDate> deadlines) {
    }

    public record ReopenRequest(@NotNull Stage stage, @NotBlank @Size(max = 500) String reason,
                                @NotNull LocalDate dueDate) {
    }

    private final LaunchService launchService;
    private final ReviewerService reviewers;
    private final CycleOperationsService operations;

    @GetMapping("/cycles/{id}/launch-preview")
    @PreAuthorize("hasAuthority('CYCLES:VIEW')")
    public LaunchService.Plan preview(@PathVariable long id) {
        return launchService.preview(id);
    }

    @PostMapping("/cycles/{id}/launch")
    @PreAuthorize("hasAuthority('CYCLES:LAUNCH')")
    public LaunchService.Plan launch(@PathVariable long id) {
        return launchService.launch(id);
    }

    @GetMapping("/cycles/{id}/reviewers")
    @PreAuthorize("hasAuthority('REVIEWER_ASSIGNMENT:VIEW')")
    public PageResponse<ReviewerService.Assignment> reviewers(@PathVariable long id,
                                                              @RequestParam(defaultValue = "") String q,
                                                              @RequestParam(defaultValue = "0") int page,
                                                              @RequestParam(defaultValue = "20") int size) {
        var paging = Paging.of(page, size, Sort.unsorted());
        return reviewers.list(id, q, paging.getPageNumber(), paging.getPageSize());
    }

    @PutMapping("/cycles/{id}/reviewers/{employeeId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('REVIEWER_ASSIGNMENT:EDIT')")
    public void assign(@PathVariable long id, @PathVariable long employeeId,
                       @Valid @RequestBody ReviewersRequest r) {
        reviewers.assign(id, employeeId, r.l1(), r.l2(), r.l3(), r.reason());
    }

    @GetMapping("/cycles/{id}/reviewers/export")
    @PreAuthorize("hasAuthority('REVIEWER_ASSIGNMENT:EXPORT')")
    public ResponseEntity<byte[]> export(@PathVariable long id) {
        List<List<Object>> rows = reviewers.all(id, "").stream()
                .map(a -> java.util.Arrays.<Object>asList(a.employeeCode(), a.l1Code(), a.l2Code(), a.l3Code(),
                        a.employeeName()))
                .toList();
        return Xlsx.download("reviewers.xlsx",
                List.of("Employee code", "L1 code", "L2 code", "L3 code", "Employee name"), rows);
    }

    @PostMapping(value = "/cycles/{id}/reviewers/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('REVIEWER_ASSIGNMENT:IMPORT')")
    public Map<String, Integer> importFile(@PathVariable long id, @RequestParam("file") MultipartFile file) {
        var rows = Xlsx.read(file, 4).stream()
                .map(v -> new ReviewerService.CodeRow(v.get(0), v.get(1), v.get(2), v.get(3)))
                .toList();
        return Map.of("updated", reviewers.importRows(id, rows));
    }

    @GetMapping("/cycles/{id}/progress")
    @PreAuthorize("hasAuthority('CYCLE_PROGRESS:VIEW')")
    public CycleOperationsService.Progress progress(@PathVariable long id) {
        return operations.progress(id);
    }

    @PostMapping("/cycles/{id}/extend")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('CYCLE_PROGRESS:EXTEND')")
    public void extend(@PathVariable long id, @Valid @RequestBody ExtendRequest r) {
        operations.extend(id, r.goalSettingEnd(), r.deadlines() == null ? Map.of() : r.deadlines());
    }

    @PostMapping("/employee-cycles/{id}/reopen")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('CYCLE_PROGRESS:REOPEN')")
    public void reopen(@PathVariable long id, @Valid @RequestBody ReopenRequest r) {
        operations.reopen(id, r.stage(), r.reason(), r.dueDate());
    }

    @PostMapping("/cycles/{id}/release")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('CYCLES:RELEASE')")
    public void release(@PathVariable long id) {
        operations.release(id);
    }

    @PostMapping("/cycles/{id}/close")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('CYCLES:CLOSE')")
    public void close(@PathVariable long id) {
        operations.close(id);
    }
}
