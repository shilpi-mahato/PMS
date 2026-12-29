package com.pms.performance_management_system.appraisal.service;


import com.pms.performance_management_system.appraisal.domain.Stage;
import com.pms.performance_management_system.common.audit.AuditLog;
import com.pms.performance_management_system.common.Db.Db;
import com.pms.performance_management_system.common.Db.Row;
import com.pms.performance_management_system.notification.NotificationService;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** Deadline rules run by the scheduler. Every method is safe to run more than once. */
@Service
@RequiredArgsConstructor
@Transactional(isolation = Isolation.READ_COMMITTED)
@Slf4j
public class DeadlineService {

    private final Db db;
    private final EmployeeCycles employeeCycles;
    private final AppraisalService appraisals;
    private final NotificationService notifications;
    private final AuditLog audit;
    private final Clock clock;

    /** Removes exited employees from running cycles and expires legacy additional-KPI requests. */
    public void housekeeping() {
        LocalDateTime now = LocalDateTime.now(clock);
        Long job = db.find("SELECT user_id FROM app_user WHERE username = 'SYSTEM_JOB'").orElseThrow().id("user_id");
        db.update("""
                UPDATE employee_cycle ec
                JOIN employee e ON e.employee_id = ec.employee_id
                JOIN performance_cycle c ON c.cycle_id = ec.cycle_id
                SET ec.removed_at = ?, ec.removed_by = ?, ec.removal_reason = 'Employee is no longer active',
                    ec.version = ec.version + 1
                WHERE c.status IN ('LAUNCHED', 'RELEASED') AND ec.progress_status <> 'RELEASED'
                  AND ec.removed_at IS NULL AND e.employment_status <> 'ACTIVE'""",
                now, job);
        db.update("""
                UPDATE kpi_request q
                JOIN employee_cycle ec ON ec.employee_cycle_id = q.employee_cycle_id
                JOIN performance_cycle c ON c.cycle_id = ec.cycle_id
                SET q.status = 'EXPIRED'
                WHERE q.request_type = 'EXISTING' AND q.status = 'PENDING' AND c.goal_setting_end < ?""",
                LocalDate.now(clock));
    }

    @Transactional(readOnly = true)
    public List<Long> openEmployeeCycles() {
        return db.list("""
                SELECT ec.employee_cycle_id FROM employee_cycle ec
                JOIN performance_cycle c ON c.cycle_id = ec.cycle_id
                WHERE c.status IN ('LAUNCHED', 'RELEASED') AND ec.removed_at IS NULL
                  AND ec.progress_status NOT IN ('L3_SUBMITTED', 'RELEASED')""")
                .stream().map(r -> r.num("employee_cycle_id")).toList();
    }

    @Transactional(readOnly = true)
    public List<Long> goalSettingReminderEmployeeCycles() {
        LocalDate today = LocalDate.now(clock);
        return db.list("""
                SELECT ec.employee_cycle_id FROM employee_cycle ec
                JOIN performance_cycle c ON c.cycle_id = ec.cycle_id
                JOIN employee e ON e.employee_id = ec.employee_id
                WHERE c.status = 'LAUNCHED' AND ec.removed_at IS NULL
                  AND e.employment_status = 'ACTIVE' AND ec.goal_setting_completed = FALSE
                  AND c.goal_setting_end IN (?, ?)""", today.plusDays(3), today.plusDays(1))
                .stream().map(r -> r.num("employee_cycle_id")).toList();
    }

    /** Auto-submits a complete overdue draft, otherwise marks it missed and tells HR. */
    public void processOverdue(long employeeCycleId) {
        Row ec = employeeCycles.lock(employeeCycleId);
        Stage stage = Stage.waitingFor(ec.str("progress_status")).orElse(null);
        if (stage == null || ec.date("removed_at") != null
                || !List.of("LAUNCHED", "RELEASED").contains(ec.str("cycle_status"))
                || "RELEASED".equals(ec.str("progress_status"))
                || !employeeCycles.dueDate(ec, stage).isBefore(LocalDate.now(clock))) {
            return;
        }
        Row evaluation = appraisals.findOrCreate(ec, stage, null);
        if (!"DRAFT".equals(evaluation.str("status")) || appraisals.submit(ec, stage, true, null)) {
            return;
        }
        db.update("UPDATE evaluation SET status = 'MISSED', version = version + 1 WHERE evaluation_id = ?",
                evaluation.num("evaluation_id"));
        audit.record("EVALUATION", evaluation.num("evaluation_id"), "MISSED", null, stage.name());
        log.warn("Evaluation missed employeeCycleId={} stage={} evaluationId={}",
                employeeCycleId, stage, evaluation.num("evaluation_id"));
        notifications.notifyHr("MISSED", "A review deadline was missed",
                ec.str("employee_name") + ": the " + stage + " review was not completed in time.",
                ec.num("cycle_id"), employeeCycleId,
                "MISSED:" + employeeCycleId + ":" + stage + ":" + employeeCycles.dueDate(ec, stage));
    }

    /** Reminds the pending person 3 days and 1 day before the deadline. */
    public void remind(long employeeCycleId) {
        Row ec = employeeCycles.lock(employeeCycleId);
        if ("RELEASED".equals(ec.str("progress_status")) || ec.date("removed_at") != null
                || !"ACTIVE".equals(ec.str("employment_status"))
                || !List.of("LAUNCHED", "RELEASED").contains(ec.str("cycle_status"))) {
            return;
        }
        Stage.waitingFor(ec.str("progress_status")).ifPresent(stage -> {
            LocalDate due = employeeCycles.dueDate(ec, stage);
            long days = due.toEpochDay() - LocalDate.now(clock).toEpochDay();
            if (days == 3 || days == 1) {
                notifications.notify(ec.num(stage.reviewerColumn), "REMINDER", "Review deadline approaching",
                        "The " + stage + " review for " + ec.str("employee_name") + " is due on " + due + ".",
                        ec.num("cycle_id"), employeeCycleId,
                        "REMIND:" + employeeCycleId + ":" + stage + ":" + due + ":" + days);
            }
        });
    }

    /** Reminds an active employee who has not marked goal setting complete. */
    public void remindGoalSetting(long employeeCycleId) {
        Row ec = employeeCycles.lock(employeeCycleId);
        if (!"LAUNCHED".equals(ec.str("cycle_status"))
                || !"ACTIVE".equals(ec.str("employment_status"))
                || ec.date("removed_at") != null
                || !Boolean.FALSE.equals(goalSettingCompleted(ec))) {
            return;
        }
        LocalDate due = ec.date("goal_setting_end");
        long days = due.toEpochDay() - LocalDate.now(clock).toEpochDay();
        if (days == 3 || days == 1) {
            notifications.notify(ec.num("employee_id"), "GOAL_SETTING_REMINDER",
                    "Goal-setting deadline approaching",
                    "Complete goal setting for " + ec.str("cycle_name") + " by " + due + ".",
                    ec.num("cycle_id"), employeeCycleId,
                    "GOAL_SETTING:" + employeeCycleId + ":" + due + ":" + days);
        }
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
