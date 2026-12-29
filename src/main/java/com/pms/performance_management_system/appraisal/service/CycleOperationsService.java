package com.pms.performance_management_system.appraisal.service;


import com.pms.performance_management_system.appraisal.domain.Stage;
import com.pms.performance_management_system.common.audit.AuditLog;
import com.pms.performance_management_system.common.Db.Db;
import com.pms.performance_management_system.common.Db.Row;
import com.pms.performance_management_system.common.exception_handling.BusinessRuleException;
import com.pms.performance_management_system.common.exception_handling.ConflictException;
import com.pms.performance_management_system.common.exception_handling.ResourceNotFoundException;
import com.pms.performance_management_system.common.security.CurrentUser;
import com.pms.performance_management_system.notification.NotificationService;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** HR actions on a running cycle: progress, extend, reopen, release, close. */
@Service
@RequiredArgsConstructor
@Transactional(isolation = Isolation.READ_COMMITTED)
@Slf4j
public class CycleOperationsService {

    private static final LocalDate MAX_SUPPORTED_DEADLINE = LocalDate.of(9999, 12, 31);

    public record Overdue(long employeeCycleId, String employeeCode, String employeeName, Stage stage,
                          LocalDate dueDate) {
    }

    public record Skipped(String employeeCode, String reason) {
    }

    public record Reopenable(long employeeCycleId, String employeeCode, String employeeName, Stage stage,
                             String status) {
    }

    public record Progress(Map<String, Long> counts, int percentComplete, List<Overdue> overdue,
                           List<Skipped> skipped, List<Reopenable> reopenable) {
    }

    private final Db db;
    private final EmployeeCycles employeeCycles;
    private final ReleaseReadiness releaseReadiness;
    private final CurrentUser currentUser;
    private final NotificationService notifications;
    private final AuditLog audit;
    private final Clock clock;

    @Transactional(readOnly = true)
    public Progress progress(long cycleId) {
        Map<String, Long> counts = new LinkedHashMap<>();
        List<Overdue> overdue = new ArrayList<>();
        long total = 0;
        long done = 0;
        for (Row r : db.list("""
                SELECT ec.employee_cycle_id, ec.progress_status, e.employee_code,
                       CONCAT(e.first_name, ' ', e.last_name) AS employee_name,
                       COALESCE(v.due_date_override,
                           CASE ec.progress_status
                               WHEN 'NOT_STARTED' THEN c.self_review_end
                               WHEN 'SELF_SUBMITTED' THEN c.l1_review_end
                               WHEN 'L1_SUBMITTED' THEN c.l2_review_end
                               WHEN 'L2_SUBMITTED' THEN c.l3_review_end
                           END) AS due_date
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
                WHERE ec.cycle_id = ? AND ec.removed_at IS NULL""", cycleId)) {
            String status = r.str("progress_status");
            counts.merge(status, 1L, Long::sum);
            total++;
            Stage stage = Stage.waitingFor(status).orElse(null);
            done += Stage.completedStages(status);
            if (stage != null) {
                LocalDate due = r.date("due_date");
                if (due.isBefore(LocalDate.now(clock))) {
                    overdue.add(new Overdue(r.num("employee_cycle_id"), r.str("employee_code"),
                            r.str("employee_name"), stage, due));
                }
            }
        }
        List<Skipped> skipped = db.list("""
                SELECT e.employee_code, s.reason FROM cycle_skipped_employee s
                JOIN employee e ON e.employee_id = s.employee_id WHERE s.cycle_id = ?""", cycleId)
                .stream().map(r -> new Skipped(r.str("employee_code"), r.str("reason"))).toList();
        List<Reopenable> reopenable = db.list("""
                SELECT ec.employee_cycle_id, e.employee_code,
                       CONCAT(e.first_name, ' ', e.last_name) AS employee_name,
                       v.evaluation_type AS stage, v.status
                FROM employee_cycle ec
                JOIN performance_cycle c ON c.cycle_id = ec.cycle_id AND c.status IN ('LAUNCHED', 'RELEASED')
                JOIN employee e ON e.employee_id = ec.employee_id
                JOIN evaluation v ON v.employee_cycle_id = ec.employee_cycle_id
                WHERE ec.cycle_id = ? AND ec.removed_at IS NULL
                  AND ec.progress_status <> 'RELEASED' AND v.status IN ('SUBMITTED', 'MISSED')
                ORDER BY e.employee_code, v.evaluation_type""", cycleId)
                .stream().map(r -> new Reopenable(r.num("employee_cycle_id"), r.str("employee_code"),
                        r.str("employee_name"), Stage.valueOf(r.str("stage")), r.str("status")))
                .toList();
        int percent = total == 0 ? 0 : (int) (done * 100 / (total * Stage.values().length));
        return new Progress(counts, percent, overdue, skipped, reopenable);
    }

    /** New dates for the stages given; omitted stages keep their date. */
    public void extend(long cycleId, LocalDate goalSettingEnd, Map<Stage, LocalDate> changes) {
        Row cycle = lockCycle(cycleId, "LAUNCHED");
        LocalDate today = LocalDate.now(clock);
        LocalDate originalGoal = cycle.date("goal_setting_end");
        LocalDate goal = goalSettingEnd == null ? originalGoal : goalSettingEnd;
        if (goal.isAfter(MAX_SUPPORTED_DEADLINE)) {
            throw new BusinessRuleException("The revised deadlines exceed the supported date range");
        }
        if (goal.isBefore(originalGoal)) {
            throw new BusinessRuleException("Deadlines may only be extended, not shortened");
        }
        if (!goal.equals(originalGoal) && goal.isBefore(today)) {
            throw new BusinessRuleException("A deadline cannot be moved before today");
        }
        Map<Stage, LocalDate> requested = changes == null ? Map.of() : changes;
        Map<Stage, LocalDate> dates = new LinkedHashMap<>();
        long cascadeDays = ChronoUnit.DAYS.between(originalGoal, goal);
        for (Stage stage : Stage.values()) {
            LocalDate original = cycle.date(stage.deadlineColumn);
            LocalDate requestedDate = requested.get(stage);
            if (requested.containsKey(stage) && requestedDate == null) {
                throw new BusinessRuleException("A new deadline is required for the selected stage");
            }
            if (requestedDate != null && requestedDate.isBefore(original)) {
                throw new BusinessRuleException("Deadlines may only be extended, not shortened");
            }
            if (requestedDate != null && !requestedDate.equals(original) && requestedDate.isBefore(today)) {
                throw new BusinessRuleException("A deadline cannot be moved before today");
            }
            LocalDate cascaded;
            try {
                cascaded = original.plusDays(cascadeDays);
            } catch (DateTimeException ex) {
                throw new BusinessRuleException("The revised deadlines exceed the supported date range");
            }
            LocalDate date = requestedDate != null && requestedDate.isAfter(cascaded) ? requestedDate : cascaded;
            if (date.isAfter(MAX_SUPPORTED_DEADLINE)) {
                throw new BusinessRuleException("The revised deadlines exceed the supported date range");
            }
            dates.put(stage, date);
            cascadeDays = ChronoUnit.DAYS.between(original, date);
        }
        LocalDate previous = goal;
        for (Stage stage : Stage.values()) {
            LocalDate date = dates.get(stage);
            if (!date.isAfter(previous)) {
                throw new BusinessRuleException("Deadlines must stay in order: goal setting, self, L1, L2, L3");
            }
            if (!date.equals(cycle.date(stage.deadlineColumn)) && date.isBefore(today)) {
                throw new BusinessRuleException("A deadline cannot be moved before today");
            }
            previous = date;
        }
        long userId = currentUser.userId();
        LocalDateTime now = LocalDateTime.now(clock);
        db.update("""
                UPDATE performance_cycle SET goal_setting_end = ?, self_review_end = ?, l1_review_end = ?,
                    l2_review_end = ?, l3_review_end = ?, version = version + 1, modified_at = ?, modified_by = ?
                WHERE cycle_id = ?""", goal, dates.get(Stage.SELF), dates.get(Stage.L1), dates.get(Stage.L2),
                dates.get(Stage.L3), now, userId, cycleId);
        for (Map.Entry<Stage, LocalDate> d : dates.entrySet()) {
            if (d.getValue().isAfter(cycle.date(d.getKey().deadlineColumn))) {
                // An older per-person date from a reopen must not cut the extension short.
                db.update("""
                        UPDATE evaluation e JOIN employee_cycle ec ON ec.employee_cycle_id = e.employee_cycle_id
                        SET e.due_date_override = NULL
                        WHERE ec.cycle_id = ? AND e.evaluation_type = ? AND e.due_date_override < ?""",
                        cycleId, d.getKey().name(), d.getValue());
                db.update("""
                        UPDATE evaluation e JOIN employee_cycle ec ON ec.employee_cycle_id = e.employee_cycle_id
                        SET e.status = 'DRAFT', e.version = e.version + 1
                        WHERE ec.cycle_id = ? AND e.evaluation_type = ? AND e.status = 'MISSED'""",
                        cycleId, d.getKey().name());
            }
        }
        audit.record("CYCLE", cycleId, "EXTEND", userId,
                "goal=" + cycle.date("goal_setting_end") + "->" + goal + " new=" + dates);
        log.info("Cycle deadline extended cycleId={} modifiedBy={} goalSettingEnd={}", cycleId, userId, goal);
    }

    /** Reopens a stage. Later stages were based on it, so they return to draft as well. */
    public void reopen(long employeeCycleId, Stage stage, String reason, LocalDate dueDate) {
        Row ec = employeeCycles.lock(employeeCycleId);
        if (!( "LAUNCHED".equals(ec.str("cycle_status")) || "RELEASED".equals(ec.str("cycle_status")))
                || "RELEASED".equals(ec.str("progress_status")) || ec.date("removed_at") != null) {
            throw new BusinessRuleException("Only unfinished reviews in an open cycle can be reopened");
        }
        if (dueDate.isBefore(LocalDate.now(clock))) {
            throw new BusinessRuleException("The new due date cannot be in the past");
        }
        LocalDate previousDeadline = stage == Stage.SELF
                ? ec.date("goal_setting_end")
                : ec.date(Stage.values()[stage.ordinal() - 1].deadlineColumn);
        if (!dueDate.isAfter(previousDeadline)) {
            throw new BusinessRuleException("The reopened deadline must follow the previous stage deadline");
        }
        for (int i = stage.ordinal() + 1; i < Stage.values().length; i++) {
            Stage laterStage = Stage.values()[i];
            if (!dueDate.isBefore(ec.date(laterStage.deadlineColumn))) {
                throw new BusinessRuleException("The reopened deadline conflicts with the " + laterStage
                        + " deadline; extend the cycle deadlines first");
            }
        }
        int reached = Stage.waitingFor(ec.str("progress_status")).map(Stage::ordinal).orElse(Stage.values().length);
        boolean exists = db.count("""
                SELECT COUNT(*) AS n FROM evaluation WHERE employee_cycle_id = ? AND evaluation_type = ?
                AND status IN ('SUBMITTED', 'MISSED')""", employeeCycleId, stage.name()) > 0;
        if (!exists || stage.ordinal() > reached) {
            throw new BusinessRuleException("Only a submitted or missed stage can be reopened");
        }
        long userId = currentUser.userId();
        LocalDateTime now = LocalDateTime.now(clock);
        for (Stage s : Stage.values()) {
            if (s.ordinal() >= stage.ordinal()) {
                db.update("""
                        UPDATE evaluation SET status = 'DRAFT', submitted_at = NULL, overall_score = NULL,
                            auto_submitted = FALSE, due_date_override = ?,
                            version = version + 1, modified_at = ?, modified_by = ?
                        WHERE employee_cycle_id = ? AND evaluation_type = ?""",
                        s == stage ? dueDate : null, now, userId, employeeCycleId, s.name());
            }
        }
        db.update("""
                UPDATE employee_cycle SET progress_status = ?, final_rating = NULL, version = version + 1,
                    modified_at = ?, modified_by = ? WHERE employee_cycle_id = ?""",
                stage.waitingStatus, now, userId, employeeCycleId);
        audit.record("EMPLOYEE_CYCLE", employeeCycleId, "REOPEN", userId, stage + " until " + dueDate + ": " + reason);
        log.warn("Evaluation reopened cycleId={} employeeCycleId={} stage={} modifiedBy={}",
                ec.num("cycle_id"), employeeCycleId, stage, userId);
        notifications.notify(ec.num(stage.reviewerColumn), "REOPENED", "A review was reopened",
                "HR reopened the " + stage + " review for " + ec.str("employee_name") + ". Due " + dueDate + ".",
                ec.num("cycle_id"), employeeCycleId, "REOPEN:" + employeeCycleId + ":" + stage + ":" + now);
    }

    public void release(long cycleId) {
        Row cycle = db.find("SELECT * FROM performance_cycle WHERE cycle_id = ? FOR UPDATE", cycleId)
                .orElseThrow(() -> new ResourceNotFoundException("Cycle not found"));
        if (!"LAUNCHED".equals(cycle.str("status")) && !"RELEASED".equals(cycle.str("status"))) {
            throw new BusinessRuleException("The cycle must be LAUNCHED or RELEASED");
        }
        List<ReleaseReadiness.IncompleteEmployee> incomplete = releaseReadiness
                .incompleteByCycleIds(List.of(cycleId))
                .getOrDefault(cycleId, List.of());
        if (!incomplete.isEmpty()) {
            String details = incomplete.stream()
                    .map(employee -> employee.employeeCode() + ": "
                            + String.join(", ", employee.pendingStages()))
                    .collect(java.util.stream.Collectors.joining("; "));
            throw new ConflictException("INCOMPLETE_REVIEWS",
                    "Cannot release this cycle until every eligible employee has submitted Self Review, L1, L2, "
                            + "and L3 with valid scores. Incomplete reviews: " + details);
        }
        long userId = currentUser.userId();
        LocalDateTime now = LocalDateTime.now(clock);
        List<Row> released = db.list("""
                SELECT employee_cycle_id, employee_id FROM employee_cycle
                WHERE cycle_id = ? AND removed_at IS NULL AND progress_status = 'L3_SUBMITTED'""", cycleId);
        db.update("""
                UPDATE employee_cycle SET progress_status = 'RELEASED', released_at = ?, released_by = ?,
                    version = version + 1, modified_at = ?, modified_by = ?
                WHERE cycle_id = ? AND removed_at IS NULL AND progress_status = 'L3_SUBMITTED'""",
                now, userId, now, userId, cycleId);
        db.update("""
                UPDATE performance_cycle SET status = 'RELEASED', released_at = COALESCE(released_at, ?),
                    version = version + 1,
                    modified_at = ?, modified_by = ? WHERE cycle_id = ?""", now, now, userId, cycleId);
        audit.record("CYCLE", cycleId, "RELEASE", userId, released.size() + " employee results released");
        log.info("Cycle result released cycleId={} released={} modifiedBy={}",
                cycleId, released.size(), userId);
        for (Row r : released) {
            notifications.notify(r.num("employee_id"), "RELEASED", "Your appraisal result is available",
                    "Your score for " + cycle.str("cycle_name") + " is now visible.", cycleId,
                    r.num("employee_cycle_id"), "RELEASE:" + r.num("employee_cycle_id"));
        }
    }

    public void close(long cycleId) {
        lockCycle(cycleId, "RELEASED");
        long userId = currentUser.userId();
        LocalDateTime now = LocalDateTime.now(clock);
        db.update("""
                UPDATE performance_cycle SET status = 'CLOSED', closed_at = ?, version = version + 1,
                    modified_at = ?, modified_by = ? WHERE cycle_id = ?""", now, now, userId, cycleId);
        audit.record("CYCLE", cycleId, "CLOSE", userId, null);
        log.info("Cycle closed cycleId={} modifiedBy={}", cycleId, userId);
    }

    private Row lockCycle(long cycleId, String requiredStatus) {
        Row cycle = db.find("SELECT * FROM performance_cycle WHERE cycle_id = ? FOR UPDATE", cycleId)
                .orElseThrow(() -> new ResourceNotFoundException("Cycle not found"));
        if (!requiredStatus.equals(cycle.str("status"))) {
            throw new BusinessRuleException("The cycle must be " + requiredStatus);
        }
        return cycle;
    }
}

