package com.pms.performance_management_system.appraisal.service;

import com.pms.performance_management_system.appraisal.domain.Scoring;
import com.pms.performance_management_system.appraisal.domain.Stage;
import com.pms.performance_management_system.common.audit.AuditLog;
import com.pms.performance_management_system.common.Db.Db;
import com.pms.performance_management_system.common.Db.Row;
import com.pms.performance_management_system.common.exception_handling.BusinessRuleException;
import com.pms.performance_management_system.common.exception_handling.ConflictException;
import com.pms.performance_management_system.common.security.CurrentUser;
import com.pms.performance_management_system.kpi_management.dto.PageResponse;
import com.pms.performance_management_system.notification.NotificationService;
import com.pms.performance_management_system.performance_cycle_management.entity.L3ScoringMethod;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** Viewing, drafting and submitting reviews for all four stages. */
@Service
@RequiredArgsConstructor
@Transactional(isolation = Isolation.READ_COMMITTED)
@Slf4j
public class AppraisalService {

    public record Rating(Long kpiId, Integer rating, String comment) {
    }

    public record ReviewRequest(Long version, String comments, BigDecimal overallScore, List<Rating> ratings,
                                L3ScoringMethod scoringMethod) {
    }

    public record Kpi(long id, String category, BigDecimal weightage, String name, String description,
                      String target, boolean additional) {
    }

    public record Evaluation(Stage stage, String status, BigDecimal score, BigDecimal draftOverallScore,
                             String comments, L3ScoringMethod scoringMethod, long version, List<Rating> ratings) {
    }

    public record View(long id, String cycle, String employeeCode, String employeeName, String progress,
                       BigDecimal finalRating, Map<Stage, LocalDate> deadlines,
                       List<Kpi> kpis,
                       List<Evaluation> evaluations, Stage myStage, boolean editable, boolean goalSettingOpen,
                       Boolean goalSettingCompleted, LocalDateTime goalSettingCompletedAt) {
    }

    public record Item(long id, String cycle, String employeeCode, String employeeName, String progress,
                       Stage stage, LocalDate dueDate, boolean goalSettingOpen) {
    }

    private static final int MIN_COMMENT = 10;

    private final Db db;
    private final EmployeeCycles employeeCycles;
    private final CurrentUser currentUser;
    private final NotificationService notifications;
    private final AuditLog audit;
    private final Clock clock;

    // ---------------------------------------------------------------- reads

    @Transactional(readOnly = true)
    public PageResponse<Item> myAppraisals(String query, int page, int size) {
        String like = likePattern(query);
        String from = """
                FROM employee_cycle ec
                JOIN performance_cycle c ON c.cycle_id = ec.cycle_id
                JOIN employee e ON e.employee_id = ec.employee_id
                LEFT JOIN evaluation v
                    ON v.employee_cycle_id = ec.employee_cycle_id AND v.evaluation_type = 'SELF'
                WHERE ec.employee_id = ? AND ec.removed_at IS NULL
                  AND (c.cycle_name LIKE ? ESCAPE '!' OR e.employee_code LIKE ? ESCAPE '!'
                       OR CONCAT(e.first_name, ' ', e.last_name) LIKE ? ESCAPE '!')
                """;
        long total = db.count("SELECT COUNT(*) AS n " + from, currentUser.employeeId(), like, like, like);
        List<Item> items = db.list("""
                SELECT ec.employee_cycle_id, ec.progress_status, c.cycle_name, c.goal_setting_end,
                       e.employee_code,
                       CONCAT(e.first_name, ' ', e.last_name) AS employee_name,
                       COALESCE(v.due_date_override, c.self_review_end) AS due_date
                """ + from + """
                ORDER BY ec.employee_cycle_id DESC LIMIT ? OFFSET ?""",
                        currentUser.employeeId(), like, like, like, size, (long) page * size)
                .stream().map(r -> item(r, Stage.SELF)).toList();
        return new PageResponse<>(items, page, size, total);
    }

    @Transactional(readOnly = true)
    public PageResponse<Item> pendingReviews(String query, Stage stage, int page, int size) {
        if (stage == Stage.SELF) {
            throw new BusinessRuleException("Review stage must be L1, L2, or L3");
        }
        long me = currentUser.employeeId();
        String like = likePattern(query);
        String status = stage == null ? null : stage.waitingStatus;
        String from = """
                FROM employee_cycle ec
                JOIN performance_cycle c ON c.cycle_id = ec.cycle_id
                JOIN employee e ON e.employee_id = ec.employee_id
                LEFT JOIN evaluation v
                    ON v.employee_cycle_id = ec.employee_cycle_id
                    AND v.evaluation_type = CASE ec.progress_status
                        WHEN 'NOT_STARTED' THEN 'SELF'
                        WHEN 'SELF_SUBMITTED' THEN 'L1'
                        WHEN 'L1_SUBMITTED' THEN 'L2'
                        WHEN 'L2_SUBMITTED' THEN 'L3'
                    END
                WHERE c.status IN ('LAUNCHED', 'RELEASED') AND ec.removed_at IS NULL
                  AND ec.progress_status <> 'RELEASED' AND (
                      (ec.l1_reviewer_id = ? AND ec.progress_status = 'SELF_SUBMITTED')
                   OR (ec.l2_reviewer_id = ? AND ec.progress_status = 'L1_SUBMITTED')
                   OR (ec.l3_reviewer_id = ? AND ec.progress_status = 'L2_SUBMITTED'))
                  AND (? IS NULL OR ec.progress_status = ?)
                  AND (c.cycle_name LIKE ? ESCAPE '!' OR e.employee_code LIKE ? ESCAPE '!'
                       OR CONCAT(e.first_name, ' ', e.last_name) LIKE ? ESCAPE '!')
                """;
        Object[] args = {me, me, me, status, status, like, like, like};
        long total = db.count("SELECT COUNT(*) AS n " + from, args);
        List<Item> items = db.list("""
                SELECT ec.employee_cycle_id, ec.progress_status, c.cycle_name, e.employee_code,
                       CONCAT(e.first_name, ' ', e.last_name) AS employee_name,
                       COALESCE(v.due_date_override,
                           CASE ec.progress_status
                               WHEN 'NOT_STARTED' THEN c.self_review_end
                               WHEN 'SELF_SUBMITTED' THEN c.l1_review_end
                               WHEN 'L1_SUBMITTED' THEN c.l2_review_end
                               WHEN 'L2_SUBMITTED' THEN c.l3_review_end
                           END) AS due_date
                """ + from + """
                ORDER BY ec.employee_cycle_id LIMIT ? OFFSET ?""",
                        me, me, me,
                        status, status, like, like, like, size, (long) page * size)
                .stream()
                .map(r -> item(r, Stage.waitingFor(r.str("progress_status")).orElseThrow()))
                .toList();
        return new PageResponse<>(items, page, size, total);
    }

    private static String likePattern(String query) {
        String value = query == null ? "" : query.strip();
        return "%" + value.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
    }

    /** The employee's own view. Reviewer ratings and the final score appear only after release. */
    @Transactional(readOnly = true)
    public View myAppraisal(long id) {
        Row ec = requireStage(employeeCycles.get(id), Stage.SELF);
        return view(ec, Stage.SELF, "RELEASED".equals(ec.str("progress_status")));
    }

    /** A reviewer sees their own stage and the submitted stages before it. */
    @Transactional(readOnly = true)
    public View review(long id, Stage stage) {
        requireReviewStage(stage);
        return view(requireStage(employeeCycles.get(id), stage), stage, false);
    }

    /** HR view of everything; the caller must be protected by REPORTS:VIEW. */
    @Transactional(readOnly = true)
    public View forHr(long id) {
        return view(employeeCycles.get(id), null, true);
    }

    // ---------------------------------------------------------------- writes

    public View saveMine(long id, ReviewRequest request, boolean submit) {
        Row ec = write(id, Stage.SELF, request, submit);
        log.info("Employee appraisal draft {} updated employeeCycleId={} submit={}",
                ec.num("employee_cycle_id"), ec.num("employee_cycle_id"), submit);
        return view(ec, Stage.SELF, false);
    }

    public void markGoalsComplete(long id) {
        Row ec = employeeCycles.lock(id);
        if (ec.num("employee_id") != currentUser.employeeId() || ec.date("removed_at") != null) {
            throw EmployeeCycles.notFound();
        }
        if (!"ACTIVE".equals(ec.str("employment_status"))) {
            throw new BusinessRuleException("Only active employees can complete goal setting");
        }
        if (!"LAUNCHED".equals(ec.str("cycle_status"))) {
            throw new BusinessRuleException("Goal setting is only available in a launched cycle");
        }
        if (!goalSettingOpen(ec)) {
            throw new BusinessRuleException("The goal-setting window is closed");
        }
        if (Boolean.TRUE.equals(goalSettingCompleted(ec))) {
            return;
        }

        LocalDateTime now = LocalDateTime.now(clock);
        db.update("""
                UPDATE employee_cycle SET goal_setting_completed = TRUE, goal_setting_completed_at = ?,
                    version = version + 1, modified_at = ?, modified_by = ?
                WHERE employee_cycle_id = ? AND
                    (goal_setting_completed IS NULL OR goal_setting_completed = FALSE)""",
                now, now, currentUser.userId(), id);
        audit.record("EMPLOYEE_CYCLE", id, "GOAL_SETTING_COMPLETE", currentUser.userId(), null);
    }

    public View saveReview(long id, Stage stage, ReviewRequest request, boolean submit) {
        requireReviewStage(stage);
        Row ec = write(id, stage, request, submit);
        log.info("Review draft updated stage={} employeeCycleId={} submit={}",
                stage, id, submit);
        return view(ec, stage, false);
    }

    private Row write(long id, Stage stage, ReviewRequest request, boolean submit) {
        Row ec = requireStage(employeeCycles.lock(id), stage);
        requireOpen(ec, stage);
        long userId = currentUser.userId();

        Row evaluation = findOrCreate(ec, stage, userId);
        if (!"DRAFT".equals(evaluation.str("status"))) {
            throw new BusinessRuleException("This review can no longer be edited; ask HR to reopen it");
        }
        long sent = request.version() == null ? 0 : request.version();
        if (sent != evaluation.num("version")) {
            throw new ConflictException("VERSION_CONFLICT", "This review changed. Reload and try again.");
        }
        L3ScoringMethod scoringMethod = stage == Stage.L3
                ? (request.scoringMethod() == null ? scoringMethod(evaluation) : request.scoringMethod())
                : null;
        List<Rating> ratings = stage == Stage.L3 && scoringMethod == L3ScoringMethod.OVERALL
                ? List.of() : request.ratings();
        BigDecimal draftOverallScore = stage == Stage.L3 && scoringMethod == L3ScoringMethod.KPI_WISE
                ? null : request.overallScore();
        String comments = stage == Stage.L3 && scoringMethod == L3ScoringMethod.KPI_WISE
                ? null : request.comments();
        replaceRatings(id, evaluation.num("evaluation_id"), ratings, userId);
        db.update("""
                UPDATE evaluation SET overall_comments = ?, draft_overall_score = ?, version = version + 1,
                    scoring_method = ?, modified_at = ?, modified_by = ? WHERE evaluation_id = ?""",
                comments, draftOverallScore, scoringMethod == null ? null : scoringMethod.name(),
                LocalDateTime.now(clock), userId,
                evaluation.num("evaluation_id"));
        if (submit) {
            submit(ec, stage, false, userId);
            log.info("Evaluation submitted stage={} employeeCycleId={} evaluationId={} auto=false",
                    stage, id, evaluation.num("evaluation_id"));
        } else {
            audit.record("EVALUATION", evaluation.num("evaluation_id"), "DRAFT_SAVE", userId, stage.name());
        }
        return employeeCycles.get(id);
    }

    /**
     * Submits the saved draft. The caller must hold the employee_cycle lock.
     * The nightly job passes auto=true, which requires ratings but not comments.
     * Returns false only for an incomplete draft in auto mode.
     */
    boolean submit(Row ec, Stage stage, boolean auto, Long userId) {
        long id = ec.num("employee_cycle_id");
        Row evaluation = evaluation(id, stage).orElse(null);
        if (evaluation == null || !"DRAFT".equals(evaluation.str("status"))) {
            return false;
        }
        L3ScoringMethod scoringMethod = stage == Stage.L3 ? scoringMethod(evaluation) : null;
        boolean overallOnly = scoringMethod == L3ScoringMethod.OVERALL;
        List<Row> rows = db.list("""
                SELECT k.category_id, k.category_weightage_snapshot, r.rating, r.comment
                FROM employee_cycle_kpi k
                LEFT JOIN evaluation_kpi r ON r.employee_cycle_kpi_id = k.employee_cycle_kpi_id
                                          AND r.evaluation_id = ?
                WHERE k.employee_cycle_id = ?""", evaluation.num("evaluation_id"), id);

        BigDecimal score;
        String problem = null;
        if (overallOnly) {
            score = evaluation.dec("draft_overall_score");
            String comments = evaluation.str("overall_comments");
            long kpiRatings = db.count("""
                    SELECT COUNT(*) AS n FROM evaluation_kpi
                    WHERE evaluation_id = ? AND rating IS NOT NULL""", evaluation.num("evaluation_id"));
            if (kpiRatings > 0) {
                problem = "This cycle uses overall L3 evaluation; do not submit KPI-wise ratings";
            }
            if (score == null) {
                if (problem == null) {
                    problem = "Give an overall score between 1 and 5";
                }
            } else if (score.compareTo(BigDecimal.ONE) < 0 || score.compareTo(BigDecimal.valueOf(5)) > 0
                    || score.stripTrailingZeros().scale() > 0) {
                if (problem == null) {
                    problem = "Overall scores must be whole numbers from 1 to 5";
                }
            } else if (!auto && (comments == null || comments.strip().length() < MIN_COMMENT)) {
                if (problem == null) {
                    problem = "Add an overall comment of at least " + MIN_COMMENT + " characters";
                }
            }
        } else {
            if (evaluation.dec("draft_overall_score") != null) {
                problem = "This cycle uses KPI-wise evaluation; do not submit an overall score";
            }
            if (rows.stream().anyMatch(r -> r.id("rating") == null)) {
                if (problem == null) {
                    problem = "Every KPI needs a rating";
                }
            } else if (!auto && rows.stream().anyMatch(r -> r.str("comment") == null
                    || r.str("comment").strip().length() < MIN_COMMENT)) {
                if (problem == null) {
                    problem = "Every KPI needs a comment of at least " + MIN_COMMENT + " characters";
                }
            }
            score = problem != null ? null : Scoring.score(rows.stream()
                    .map(r -> new Scoring.Rated(r.num("category_id"), r.dec("category_weightage_snapshot"),
                            (int) r.num("rating")))
                    .toList());
        }
        if (problem == null && stage == Stage.SELF && db.count("""
                SELECT COUNT(*) AS n FROM kpi_request
                WHERE employee_cycle_id = ? AND status = 'PENDING'""", id) > 0) {
            problem = "Wait for your extra KPI request to be decided";
        }
        if (problem != null) {
            if (auto) {
                return false;
            }
            throw new BusinessRuleException(problem);
        }

        LocalDateTime now = LocalDateTime.now(clock);
        db.update("""
                UPDATE evaluation SET status = 'SUBMITTED', submitted_at = ?, overall_score = ?, auto_submitted = ?,
                    scoring_method = ?, version = version + 1, modified_at = ?, modified_by = ?
                WHERE evaluation_id = ?""",
                now, score, auto, scoringMethod == null ? null : scoringMethod.name(), now, userId,
                evaluation.num("evaluation_id"));
        db.update("""
                UPDATE employee_cycle SET progress_status = ?, final_rating = ?, version = version + 1,
                    modified_at = ?, modified_by = ? WHERE employee_cycle_id = ?""",
                stage.doneStatus, stage == Stage.L3 ? score : null, now, userId, id);
        audit.record("EVALUATION", evaluation.num("evaluation_id"), auto ? "AUTO_SUBMIT" : "SUBMIT", userId,
                stage.name());
        stage.next().ifPresent(next -> notifyNext(ec, next, evaluation.num("version")));
        return true;
    }

    private void notifyNext(Row ec, Stage next, long round) {
        long id = ec.num("employee_cycle_id");
        notifications.notify(ec.num(next.reviewerColumn), "REVIEW_PENDING", "A review is waiting for you",
                ec.str("employee_name") + " is ready for your " + next + " review in " + ec.str("cycle_name")
                        + ".", ec.num("cycle_id"), id, "PENDING:" + id + ":" + next + ":" + round);
    }

    // ---------------------------------------------------------------- helpers

    /** Answers 404 (not 403) to strangers so that record ids cannot be probed. */
    private Row requireStage(Row ec, Stage stage) {
        if (ec.num(stage.reviewerColumn) != currentUser.employeeId() || ec.date("removed_at") != null) {
            throw EmployeeCycles.notFound();
        }
        return ec;
    }

    private static void requireReviewStage(Stage stage) {
        if (stage == Stage.SELF) {
            throw new BusinessRuleException("Choose L1, L2 or L3");
        }
    }

    private boolean isOpen(Row ec, Stage stage) {
        return ("LAUNCHED".equals(ec.str("cycle_status")) || "RELEASED".equals(ec.str("cycle_status")))
                && !"RELEASED".equals(ec.str("progress_status"))
                && stage.waitingStatus.equals(ec.str("progress_status"))
                && (stage != Stage.SELF || !goalSettingOpen(ec))
                && !LocalDate.now(clock).isAfter(employeeCycles.dueDate(ec, stage));
    }

    private boolean goalSettingOpen(Row ec) {
        return !LocalDate.now(clock).isAfter(ec.date("goal_setting_end"));
    }

    private void requireOpen(Row ec, Stage stage) {
        if (!isOpen(ec, stage)) {
            throw new BusinessRuleException("STAGE_CLOSED", "This stage is not open: it is not yet your turn, "
                    + "it was already submitted, or the deadline has passed");
        }
    }

    private java.util.Optional<Row> evaluation(long employeeCycleId, Stage stage) {
        return db.find("SELECT * FROM evaluation WHERE employee_cycle_id = ? AND evaluation_type = ?",
                employeeCycleId, stage.name());
    }

    Row findOrCreate(Row ec, Stage stage, Long userId) {
        long id = ec.num("employee_cycle_id");
        return evaluation(id, stage).orElseGet(() -> {
            db.update("""
                    INSERT INTO evaluation (
                        employee_cycle_id, evaluator_employee_id, evaluation_type, scoring_method, created_by)
                    VALUES (?, ?, ?, ?, ?)""", id, ec.num(stage.reviewerColumn), stage.name(),
                    stage == Stage.L3 ? L3ScoringMethod.KPI_WISE.name() : null, userId);
            return evaluation(id, stage).orElseThrow();
        });
    }

    private static L3ScoringMethod scoringMethod(Row evaluation) {
        String method = evaluation.str("scoring_method");
        return method == null ? L3ScoringMethod.KPI_WISE : L3ScoringMethod.valueOf(method);
    }

    private void replaceRatings(long employeeCycleId, long evaluationId, List<Rating> ratings, long userId) {
        Set<Long> allowed = new HashSet<>();
        db.list("SELECT employee_cycle_kpi_id FROM employee_cycle_kpi WHERE employee_cycle_id = ?",
                employeeCycleId).forEach(r -> allowed.add(r.num("employee_cycle_kpi_id")));
        db.update("DELETE FROM evaluation_kpi WHERE evaluation_id = ?", evaluationId);
        Set<Long> seen = new HashSet<>();
        for (Rating r : ratings == null ? List.<Rating>of() : ratings) {
            if (r == null || !allowed.contains(r.kpiId()) || !seen.add(r.kpiId())) {
                throw new BusinessRuleException("Ratings contain an unknown or repeated KPI");
            }
            if (r.rating() != null && (r.rating() < 1 || r.rating() > 5)) {
                throw new BusinessRuleException("Ratings must be whole numbers from 1 to 5");
            }
            db.update("""
                    INSERT INTO evaluation_kpi (evaluation_id, employee_cycle_id, employee_cycle_kpi_id, rating,
                        comment, created_by) VALUES (?, ?, ?, ?, ?, ?)""",
                    evaluationId, employeeCycleId, r.kpiId(), r.rating(), r.comment(), userId);
        }
    }

    private Item item(Row ec, Stage stage) {
        return new Item(ec.num("employee_cycle_id"), ec.str("cycle_name"), ec.str("employee_code"),
                ec.str("employee_name"), ec.str("progress_status"), stage, ec.date("due_date"),
                stage == Stage.SELF && goalSettingOpen(ec));
    }

    /** viewer is null for HR. showAll also reveals later stages and the final rating. */
    private View view(Row ec, Stage viewer, boolean showAll) {
        long id = ec.num("employee_cycle_id");
        Map<Stage, LocalDate> deadlines = new LinkedHashMap<>();
        for (Stage stage : Stage.values()) {
            deadlines.put(stage, employeeCycles.dueDate(ec, stage));
        }
        List<Kpi> kpis = db.list("""
                SELECT * FROM employee_cycle_kpi WHERE employee_cycle_id = ?
                ORDER BY category_name_snapshot, display_order, employee_cycle_kpi_id""", id)
                .stream()
                .map(r -> new Kpi(r.num("employee_cycle_kpi_id"), r.str("category_name_snapshot"),
                        r.dec("category_weightage_snapshot"), r.str("kpi_name_snapshot"),
                        r.str("kpi_description_snapshot"), r.str("target_description_snapshot"),
                        "ADDITIONAL".equals(r.str("source_type"))))
                .toList();

        List<Evaluation> evaluations = new ArrayList<>();
        for (Row e : db.list("SELECT * FROM evaluation WHERE employee_cycle_id = ? ORDER BY evaluation_id", id)) {
            Stage stage = Stage.valueOf(e.str("evaluation_type"));
            boolean own = stage == viewer;
            boolean earlier = viewer != null && stage.ordinal() < viewer.ordinal()
                    && "SUBMITTED".equals(e.str("status"));
            if (!(showAll || own || earlier)) {
                continue;
            }
            List<Rating> ratings = db.list("""
                    SELECT employee_cycle_kpi_id, rating, comment FROM evaluation_kpi WHERE evaluation_id = ?""",
                            e.num("evaluation_id")).stream()
                    .map(r -> new Rating(r.num("employee_cycle_kpi_id"),
                            r.id("rating") == null ? null : (int) r.num("rating"), r.str("comment")))
                    .toList();
            evaluations.add(new Evaluation(stage, e.str("status"), e.dec("overall_score"),
                    e.dec("draft_overall_score"), e.str("overall_comments"),
                    stage == Stage.L3 ? scoringMethod(e) : null, e.num("version"), ratings));
        }
        return new View(id, ec.str("cycle_name"), ec.str("employee_code"), ec.str("employee_name"),
                ec.str("progress_status"), showAll ? ec.dec("final_rating") : null,
                deadlines, kpis, evaluations, viewer,
                viewer != null && isOpen(ec, viewer), goalSettingOpen(ec),
                goalSettingCompleted(ec), ec.dateTime("goal_setting_completed_at"));
    }

    private static Boolean goalSettingCompleted(Row ec) {
        Object value = ec.values().get("goal_setting_completed");
        if (value == null) {
            return null;
        }
        return value instanceof Boolean completed
                ? completed
                : ((Number) value).intValue() != 0;
    }
}

