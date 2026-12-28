package com.pms.performance_management_system.appraisal.service;


import com.pms.performance_management_system.common.audit.AuditLog;
import com.pms.performance_management_system.common.Db.Db;
import com.pms.performance_management_system.common.Db.Row;
import com.pms.performance_management_system.common.exception_handling.BusinessRuleException;
import com.pms.performance_management_system.common.security.CurrentUser;
import com.pms.performance_management_system.notification.NotificationService;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** Optional extra KPI: the employee asks during goal setting, the L1 reviewer decides. */
@Service
@RequiredArgsConstructor
@Transactional(isolation = Isolation.READ_COMMITTED)
public class KpiRequestService {

    public record Option(long kpiId, String category, String name, BigDecimal categoryWeightage) {
    }

    public record Request(long id, long employeeCycleId, String employeeName, String kpiName, String reason,
                          String status, String comment, String category, BigDecimal categoryWeightage) {
    }

    private final Db db;
    private final EmployeeCycles employeeCycles;
    private final CurrentUser currentUser;
    private final NotificationService notifications;
    private final AuditLog audit;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<Option> options(long employeeCycleId) {
        own(employeeCycles.get(employeeCycleId));
        return db.list("""
                SELECT k.kpi_id, c.category_name, k.kpi_name,
                       COALESCE(snapshot.category_weightage, 0) AS category_weightage
                FROM employee_cycle ec
                JOIN kpi_category c ON c.department_id = ec.department_id AND c.is_active = TRUE
                JOIN kpi k ON k.category_id = c.category_id AND k.is_active = TRUE
                LEFT JOIN (
                    SELECT category_id, MAX(category_weightage_snapshot) AS category_weightage
                    FROM employee_cycle_kpi
                    WHERE employee_cycle_id = ? AND source_type = 'STANDARD'
                    GROUP BY category_id
                ) snapshot ON snapshot.category_id = c.category_id
                WHERE ec.employee_cycle_id = ?
                  AND NOT EXISTS (
                      SELECT 1 FROM employee_cycle_kpi existing
                      WHERE existing.employee_cycle_id = ec.employee_cycle_id
                        AND existing.kpi_id = k.kpi_id
                  )
                ORDER BY c.category_name, k.kpi_name""", employeeCycleId, employeeCycleId)
                .stream()
                .map(r -> new Option(r.num("kpi_id"), r.str("category_name"), r.str("kpi_name"),
                        r.dec("category_weightage")))
                .toList();
    }

    public void create(long employeeCycleId, long kpiId, String reason) {
        Row ec = employeeCycles.lock(employeeCycleId);
        own(ec);
        requireGoalSetting(ec);
        if (options(employeeCycleId).stream().noneMatch(o -> o.kpiId() == kpiId)) {
            throw new BusinessRuleException("This KPI cannot be requested");
        }
        if (db.count("""
                SELECT COUNT(*) AS n FROM kpi_request
                WHERE employee_cycle_id = ? AND status IN ('PENDING', 'APPROVED')""", employeeCycleId) > 0) {
            throw new BusinessRuleException("Only one extra KPI is allowed per cycle");
        }
        long id = db.insert("INSERT INTO kpi_request (employee_cycle_id, kpi_id, reason, created_by) VALUES (?, ?, ?, ?)",
                employeeCycleId, kpiId, reason.strip(), currentUser.userId());
        audit.record("KPI_REQUEST", id, "CREATE", currentUser.userId(), reason.strip());
        notifications.notify(ec.num("l1_reviewer_id"), "KPI_REQUEST", "Extra KPI request",
                ec.str("employee_name") + " asked for an extra KPI.", ec.num("cycle_id"), employeeCycleId,
                "KPIREQ:" + id);
    }

    @Transactional(readOnly = true)
    public List<Request> pending() {
        return db.list("""
                SELECT q.*, CONCAT(e.first_name, ' ', e.last_name) AS employee_name,
                       k.kpi_name, c.category_name,
                       COALESCE(snapshot.category_weightage, 0) AS category_weightage
                FROM kpi_request q
                JOIN employee_cycle ec ON ec.employee_cycle_id = q.employee_cycle_id AND ec.removed_at IS NULL
                JOIN employee e ON e.employee_id = ec.employee_id
                JOIN kpi k ON k.kpi_id = q.kpi_id
                JOIN kpi_category c ON c.category_id = k.category_id
                LEFT JOIN (
                    SELECT employee_cycle_id, category_id,
                           MAX(category_weightage_snapshot) AS category_weightage
                    FROM employee_cycle_kpi
                    WHERE source_type = 'STANDARD'
                    GROUP BY employee_cycle_id, category_id
                ) snapshot ON snapshot.employee_cycle_id = ec.employee_cycle_id
                          AND snapshot.category_id = k.category_id
                WHERE ec.l1_reviewer_id = ? AND q.status = 'PENDING' ORDER BY q.kpi_request_id""",
                        currentUser.employeeId())
                .stream()
                .map(r -> new Request(r.num("kpi_request_id"), r.num("employee_cycle_id"), r.str("employee_name"),
                        r.str("kpi_name"), r.str("reason"), r.str("status"), r.str("review_comment"),
                        r.str("category_name"), r.dec("category_weightage")))
                .toList();
    }

    public void decide(long requestId, boolean approve, String comment) {
        long employeeCycleId = db.find("SELECT employee_cycle_id FROM kpi_request WHERE kpi_request_id = ?", requestId)
                .orElseThrow(EmployeeCycles::notFound).num("employee_cycle_id");
        Row ec = employeeCycles.lock(employeeCycleId);
        if (ec.num("l1_reviewer_id") != currentUser.employeeId() || ec.date("removed_at") != null) {
            throw EmployeeCycles.notFound();
        }
        requireGoalSetting(ec);
        Row request = db.find("SELECT * FROM kpi_request WHERE kpi_request_id = ?", requestId).orElseThrow();
        if (!"PENDING".equals(request.str("status"))) {
            throw new BusinessRuleException("This request was already decided");
        }
        long userId = currentUser.userId();
        LocalDateTime now = LocalDateTime.now(clock);
        db.update("""
                UPDATE kpi_request SET status = ?, reviewed_by = ?, reviewed_at = ?, review_comment = ?,
                    modified_at = ?, modified_by = ? WHERE kpi_request_id = ?""",
                approve ? "APPROVED" : "REJECTED", userId, now, comment.strip(), now, userId, requestId);
        if (approve && db.update("""
                INSERT INTO employee_cycle_kpi (employee_cycle_id, category_id, kpi_id, category_name_snapshot,
                    kpi_name_snapshot, kpi_description_snapshot, category_weightage_snapshot, source_type,
                    display_order, created_by)
                SELECT ec.employee_cycle_id, c.category_id, k.kpi_id,
                       COALESCE(snapshot.category_name, c.category_name), k.kpi_name,
                       k.description, COALESCE(snapshot.category_weightage, 0), 'ADDITIONAL', 1000, ?
                FROM employee_cycle ec
                JOIN kpi_category c ON c.department_id = ec.department_id AND c.is_active = TRUE
                JOIN kpi k ON k.category_id = c.category_id AND k.is_active = TRUE
                LEFT JOIN (
                    SELECT category_id, MAX(category_name_snapshot) AS category_name,
                           MAX(category_weightage_snapshot) AS category_weightage
                    FROM employee_cycle_kpi
                    WHERE employee_cycle_id = ? AND source_type = 'STANDARD'
                    GROUP BY category_id
                ) snapshot ON snapshot.category_id = c.category_id
                WHERE ec.employee_cycle_id = ? AND k.kpi_id = ?
                LIMIT 1""", userId, employeeCycleId, employeeCycleId, request.num("kpi_id")) == 0) {
            throw new BusinessRuleException("The requested KPI is no longer active");
        }
        audit.record("KPI_REQUEST", requestId, approve ? "APPROVE" : "REJECT", userId, comment);
        notifications.notify(ec.num("employee_id"), "KPI_DECISION", "Your extra KPI request",
                "Your request was " + (approve ? "approved." : "rejected."), ec.num("cycle_id"), employeeCycleId,
                "KPIDEC:" + requestId);
    }

    private void own(Row ec) {
        if (ec.num("employee_id") != currentUser.employeeId() || ec.date("removed_at") != null) {
            throw EmployeeCycles.notFound();
        }
    }

    private void requireGoalSetting(Row ec) {
        if (!"LAUNCHED".equals(ec.str("cycle_status")) || !"NOT_STARTED".equals(ec.str("progress_status"))
                || LocalDate.now(clock).isAfter(ec.date("goal_setting_end"))) {
            throw new BusinessRuleException("The goal-setting window is closed");
        }
    }
}

