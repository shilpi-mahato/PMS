package com.pms.performance_management_system.appraisal.controller;



import com.pms.performance_management_system.appraisal.domain.Stage;
import com.pms.performance_management_system.performance_cycle_management.entity.L3ScoringMethod;
import com.pms.performance_management_system.appraisal.service.AppraisalService;
import com.pms.performance_management_system.appraisal.service.KpiRequestService;
import com.pms.performance_management_system.common.utiity.Paging;
import com.pms.performance_management_system.kpi_management.dto.PageResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/** "My appraisal" and "My reviews". The service checks ownership on every call. */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class AppraisalController {

    public record RatingBody(@NotNull Long kpiId, Integer rating, @Size(max = 2000) String comment) {
    }

    public record ReviewBody(Long version, @Size(max = 2000) String comments,
                             @jakarta.validation.constraints.DecimalMin("1") @jakarta.validation.constraints.DecimalMax("5")
                             @jakarta.validation.constraints.Digits(integer = 1, fraction = 0) BigDecimal overallScore,
                             @Size(max = 200) List<@NotNull @Valid RatingBody> ratings,
                             L3ScoringMethod scoringMethod) {

        AppraisalService.ReviewRequest toRequest() {
            return new AppraisalService.ReviewRequest(version, comments, overallScore, ratings == null ? List.of()
                    : ratings.stream()
                    .map(r -> new AppraisalService.Rating(r.kpiId(), r.rating(), r.comment()))
                    .toList(), scoringMethod);
        }
    }

    public record KpiRequestBody(@NotNull Long kpiId, @NotBlank @Size(max = 1000) String reason) {
    }

    public record DecisionBody(@NotNull Boolean approve, @NotBlank @Size(max = 1000) String comment) {
    }

    private final AppraisalService appraisals;
    private final KpiRequestService kpiRequests;

    @GetMapping("/my/appraisals")
    @PreAuthorize("hasAuthority('MY_APPRAISAL:VIEW') and !@currentUser.isDirector()")
    public PageResponse<AppraisalService.Item> mine(@RequestParam(defaultValue = "") String q,
                                                    @RequestParam(defaultValue = "0") int page,
                                                    @RequestParam(defaultValue = "20") int size) {
        var paging = Paging.of(page, size, Sort.unsorted());
        return appraisals.myAppraisals(q, paging.getPageNumber(), paging.getPageSize());
    }

    @GetMapping("/my/appraisals/{id}")
    @PreAuthorize("hasAuthority('MY_APPRAISAL:VIEW') and !@currentUser.isDirector()")
    public AppraisalService.View mine(@PathVariable long id) {
        return appraisals.myAppraisal(id);
    }

    @PutMapping("/my/appraisals/{id}/draft")
    @PreAuthorize("hasAuthority('MY_APPRAISAL:EDIT') and !@currentUser.isDirector()")
    public AppraisalService.View saveMine(@PathVariable long id, @Valid @RequestBody ReviewBody body) {
        return appraisals.saveMine(id, body.toRequest(), false);
    }

    @PostMapping("/my/appraisals/{id}/submit")
    @PreAuthorize("hasAuthority('MY_APPRAISAL:SUBMIT') and !@currentUser.isDirector()")
    public AppraisalService.View submitMine(@PathVariable long id, @Valid @RequestBody ReviewBody body) {
        return appraisals.saveMine(id, body.toRequest(), true);
    }

    @PostMapping("/my/appraisals/{id}/goals-complete")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('MY_APPRAISAL:EDIT') and !@currentUser.isDirector()")
    public void markGoalsComplete(@PathVariable long id) {
        appraisals.markGoalsComplete(id);
    }

    @GetMapping("/my/appraisals/{id}/kpi-options")
    @PreAuthorize("hasAuthority('MY_APPRAISAL:VIEW') and !@currentUser.isDirector()")
    public List<KpiRequestService.Option> options(@PathVariable long id) {
        return kpiRequests.options(id);
    }

    @PostMapping("/my/appraisals/{id}/kpi-requests")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('MY_APPRAISAL:CREATE') and !@currentUser.isDirector()")
    public void request(@PathVariable long id, @Valid @RequestBody KpiRequestBody body) {
        kpiRequests.create(id, body.kpiId(), body.reason());
    }

    @GetMapping("/reviews/pending")
    @PreAuthorize("hasAuthority('MY_REVIEWS:VIEW')")
    public PageResponse<AppraisalService.Item> pending(@RequestParam(defaultValue = "") String q,
                                                       @RequestParam(required = false) Stage stage,
                                                       @RequestParam(defaultValue = "0") int page,
                                                       @RequestParam(defaultValue = "20") int size) {
        var paging = Paging.of(page, size, Sort.unsorted());
        return appraisals.pendingReviews(q, stage, paging.getPageNumber(), paging.getPageSize());
    }

    @GetMapping("/reviews/kpi-requests")
    @PreAuthorize("hasAuthority('MY_REVIEWS:VIEW')")
    public List<KpiRequestService.Request> pendingRequests() {
        return kpiRequests.pending();
    }

    @PostMapping("/reviews/kpi-requests/{id}/decision")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('MY_REVIEWS:APPROVE')")
    public void decide(@PathVariable long id, @Valid @RequestBody DecisionBody body) {
        kpiRequests.decide(id, body.approve(), body.comment());
    }

    @GetMapping("/reviews/{id}/{stage}")
    @PreAuthorize("hasAuthority('REVIEW_FORM:VIEW')")
    public AppraisalService.View review(@PathVariable long id, @PathVariable Stage stage) {
        return appraisals.review(id, stage);
    }

    @PutMapping("/reviews/{id}/{stage}/draft")
    @PreAuthorize("hasAuthority('REVIEW_FORM:EDIT')")
    public AppraisalService.View saveReview(@PathVariable long id, @PathVariable Stage stage,
                                            @Valid @RequestBody ReviewBody body) {
        return appraisals.saveReview(id, stage, body.toRequest(), false);
    }

    @PostMapping("/reviews/{id}/{stage}/submit")
    @PreAuthorize("hasAuthority('REVIEW_FORM:SUBMIT')")
    public AppraisalService.View submitReview(@PathVariable long id, @PathVariable Stage stage,
                                              @Valid @RequestBody ReviewBody body) {
        return appraisals.saveReview(id, stage, body.toRequest(), true);
    }
}
