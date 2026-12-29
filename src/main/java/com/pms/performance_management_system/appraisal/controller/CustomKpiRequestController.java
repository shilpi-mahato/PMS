package com.pms.performance_management_system.appraisal.controller;

import com.pms.performance_management_system.appraisal.service.KpiRequestService;
import com.pms.performance_management_system.appraisal.service.KpiRequestService.CategoryOption;
import com.pms.performance_management_system.appraisal.service.KpiRequestService.CustomRequest;
import com.pms.performance_management_system.appraisal.service.KpiRequestService.CustomSubmission;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class CustomKpiRequestController {

    public record SubmissionBody(
            @NotBlank @Size(max = 150) String proposedName,
            @NotBlank @Size(max = 1000) String description,
            @NotBlank @Size(max = 100) String suggestedCategory,
            @NotBlank @Size(max = 500) String measurementCriteria,
            @NotBlank @Size(max = 1000) String justification) {
        CustomSubmission toSubmission() {
            return new CustomSubmission(proposedName, description, suggestedCategory,
                    measurementCriteria, justification);
        }
    }

    public record DecisionBody(
            @NotNull Boolean approve,
            @Positive Long categoryId,
            @NotBlank @Size(max = 1000) String comment) {
    }

    public record CreatedRequest(long id) {
    }

    private final KpiRequestService requests;

    @GetMapping("/my/appraisals/{employeeCycleId}/custom-kpi-categories")
    @PreAuthorize("hasAuthority('MY_APPRAISAL:VIEW') and !@currentUser.isDirector()")
    public List<CategoryOption> categories(@PathVariable long employeeCycleId) {
        return requests.customCategories(employeeCycleId);
    }

    @GetMapping("/my/appraisals/{employeeCycleId}/custom-kpi-requests")
    @PreAuthorize("hasAuthority('MY_APPRAISAL:VIEW') and !@currentUser.isDirector()")
    public List<CustomRequest> history(@PathVariable long employeeCycleId) {
        return requests.customRequests(employeeCycleId);
    }

    @PostMapping("/my/appraisals/{employeeCycleId}/custom-kpi-requests")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('MY_APPRAISAL:CREATE') and !@currentUser.isDirector()")
    public CreatedRequest submit(
            @PathVariable long employeeCycleId,
            @Valid @RequestBody SubmissionBody body) {
        return new CreatedRequest(requests.submitCustom(employeeCycleId, body.toSubmission()));
    }

    @GetMapping("/kpi-requests/custom")
    @PreAuthorize("hasAuthority('HR_ADMIN') and hasAuthority('KPI_REQUESTS:VIEW')")
    public List<CustomRequest> pending() {
        return requests.pendingCustomRequests();
    }

    @PostMapping("/kpi-requests/custom/{requestId}/decision")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('HR_ADMIN') and hasAuthority('KPI_REQUESTS:APPROVE')")
    public void decide(
            @PathVariable long requestId,
            @Valid @RequestBody DecisionBody body) {
        requests.decideCustom(requestId, body.approve(), body.categoryId(), body.comment());
    }
}
