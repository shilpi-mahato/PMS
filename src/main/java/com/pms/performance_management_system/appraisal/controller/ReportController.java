package com.pms.performance_management_system.appraisal.controller;


import com.pms.performance_management_system.appraisal.service.AppraisalService;
import com.pms.performance_management_system.appraisal.service.ReportService;
import com.pms.performance_management_system.common.utiity.Paging;
import com.pms.performance_management_system.kpi_management.dto.PageResponse;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

@RestController
@RequestMapping("/api/v1/reports")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reports;
    private final AppraisalService appraisals;

    @GetMapping("/scores")
    @PreAuthorize("hasAuthority('REPORTS:VIEW')")
    public PageResponse<ReportService.Score> scores(@RequestParam long cycleId,
                                                    @RequestParam(required = false) Long departmentId,
                                                    @RequestParam(required = false) Long designationId,
                                                    @RequestParam(defaultValue = "") String q,
                                                    @RequestParam(defaultValue = "0") int page,
                                                    @RequestParam(defaultValue = "20") int size) {
        var paging = Paging.of(page, size, Sort.unsorted());
        return new PageResponse<>(
                reports.scores(cycleId, departmentId, designationId, q,
                        paging.getPageSize(), paging.getOffset()),
                paging.getPageNumber(),
                paging.getPageSize(),
                reports.scoreCount(cycleId, departmentId, designationId, q)
        );
    }

    @GetMapping("/distribution")
    @PreAuthorize("hasAuthority('REPORTS:VIEW')")
    public Map<Integer, Long> distribution(@RequestParam long cycleId,
                                           @RequestParam(required = false) Long departmentId,
                                           @RequestParam(required = false) Long designationId,
                                           @RequestParam(defaultValue = "") String q) {
        return reports.distribution(cycleId, departmentId, designationId, q);
    }

    @GetMapping("/appraisals/{id}")
    @PreAuthorize("hasAuthority('REPORTS:VIEW')")
    public AppraisalService.View appraisal(@PathVariable long id) {
        return appraisals.forHr(id);
    }

    @GetMapping("/scores/export")
    @PreAuthorize("hasAuthority('REPORTS:EXPORT')")
    public ResponseEntity<StreamingResponseBody> export(@RequestParam long cycleId,
                                                        @RequestParam(required = false) Long departmentId,
                                                        @RequestParam(required = false) Long designationId,
                                                        @RequestParam(defaultValue = "") String q) {
        return Xlsx.streamingDownload("scores.xlsx",
                List.of("Code", "Name", "Department", "Designation", "Status",
                        "Self", "L1", "L2", "L3", "Final"),
                sheet -> {
                    AtomicInteger rowIndex = new AtomicInteger(1);
                    reports.streamScores(cycleId, departmentId, designationId, q, 100_000,
                            score -> Xlsx.writeValues(sheet.createRow(rowIndex.getAndIncrement()),
                                    java.util.Arrays.asList(score.employeeCode(), score.employeeName(),
                                            score.department(), score.designation(), score.progress(),
                                            score.self(), score.l1(), score.l2(), score.l3(), score.finalRating())));
                });
    }
}

