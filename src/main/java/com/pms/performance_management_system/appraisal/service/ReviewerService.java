package com.pms.performance_management_system.appraisal.service;

import com.pms.performance_management_system.common.audit.AuditLog;
import com.pms.performance_management_system.common.Db.Db;
import com.pms.performance_management_system.common.Db.Row;
import com.pms.performance_management_system.common.exception_handling.BusinessRuleException;
import com.pms.performance_management_system.common.exception_handling.ResourceNotFoundException;
import com.pms.performance_management_system.common.security.CurrentUser;
import com.pms.performance_management_system.kpi_management.dto.PageResponse;
import com.pms.performance_management_system.notification.NotificationService;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** Reviewer assignment: overrides before launch, direct changes afterwards. */
@Service
@RequiredArgsConstructor
@Transactional(isolation = Isolation.READ_COMMITTED)
public class ReviewerService {

    public record Assignment(long employeeId, String employeeCode, String employeeName,
                             String l1Code, String l2Code, String l3Code) {
    }

    /** One import line, by employee code. */
    public record CodeRow(String employeeCode, String l1Code, String l2Code, String l3Code) {
    }

    private final Db db;
    private final CurrentUser currentUser;
    private final NotificationService notifications;
    private final AuditLog audit;
    private final Clock clock;

    @Transactional(readOnly = true)
    public PageResponse<Assignment> list(long cycleId, String q, int page, int size) {
        boolean draft = "DRAFT".equals(cycle(cycleId, "").str("status"));
        String source = draft ? """
                FROM employee e
                JOIN designation d ON d.designation_id = e.designation_id
                LEFT JOIN employee m ON m.employee_id = e.manager_id
                LEFT JOIN cycle_reviewer_override o ON o.employee_id = e.employee_id AND o.cycle_id = ?
                LEFT JOIN employee r1 ON r1.employee_id = COALESCE(o.l1_reviewer_id, e.manager_id)
                LEFT JOIN employee r2 ON r2.employee_id = COALESCE(o.l2_reviewer_id, m.manager_id)
                LEFT JOIN employee r3 ON r3.employee_id = COALESCE(o.l3_reviewer_id, (
                    SELECT CASE WHEN COUNT(*) = 1 THEN MIN(ce.employee_id) END
                    FROM employee ce
                    JOIN designation cd ON cd.designation_id = ce.designation_id
                    WHERE ce.employment_status = 'ACTIVE' AND cd.designation_code = 'DIRECTOR'
                ))
                WHERE e.employment_status = 'ACTIVE' AND e.is_appraisal_exempt = FALSE
                  AND d.designation_code <> 'DIRECTOR'
                """ : """
                FROM employee_cycle ec
                JOIN employee e ON e.employee_id = ec.employee_id
                JOIN designation d ON d.designation_id = ec.designation_id
                JOIN employee r1 ON r1.employee_id = ec.l1_reviewer_id
                JOIN employee r2 ON r2.employee_id = ec.l2_reviewer_id
                JOIN employee r3 ON r3.employee_id = ec.l3_reviewer_id
                WHERE ec.cycle_id = ? AND ec.removed_at IS NULL
                  AND d.designation_code <> 'DIRECTOR'
                """;
        String like = "%" + q.strip().replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
        String filter = """
                 AND (e.employee_code LIKE ? ESCAPE '!'
                      OR CONCAT(e.first_name, ' ', e.last_name) LIKE ? ESCAPE '!')
                """;
        List<Assignment> items = db.list("""
                SELECT e.employee_id, e.employee_code, CONCAT(e.first_name, ' ', e.last_name) AS name,
                       r1.employee_code AS l1, r2.employee_code AS l2, r3.employee_code AS l3
                """ + source + filter + """
                ORDER BY e.employee_code LIMIT ? OFFSET ?""",
                        cycleId, like, like, size, (long) page * size)
                .stream()
                .map(r -> new Assignment(r.num("employee_id"), r.str("employee_code"), r.str("name"),
                        r.str("l1"), r.str("l2"), r.str("l3")))
                .toList();
        long total = db.count("SELECT COUNT(*) AS n " + source + filter, cycleId, like, like);
        return new PageResponse<>(items, page, size, total);
    }

    public List<Assignment> all(long cycleId, String q) {
        List<Assignment> result = new java.util.ArrayList<>();
        int page = 0;
        PageResponse<Assignment> next;
        do {
            next = list(cycleId, q, page++, 100);
            result.addAll(next.items());
        } while (result.size() < next.total());
        return List.copyOf(result);
    }

    public void assign(long cycleId, long employeeId, long l1, long l2, long l3, String reason) {
        Row cycle = cycle(cycleId, " FOR UPDATE");
        apply(cycle, employeeId, l1, l2, l3, reason);
    }

    /** All rows are applied or none. Returns the number of rows. */
    public int importRows(long cycleId, List<CodeRow> rows) {
        Row cycle = cycle(cycleId, " FOR UPDATE");
        Map<String, Long> ids = new HashMap<>();
        db.list("SELECT employee_id, employee_code FROM employee")
                .forEach(r -> ids.put(r.str("employee_code").toUpperCase(), r.num("employee_id")));
        int line = 1;
        for (CodeRow row : rows) {
            line++;
            Long[] found = new Long[4];
            String[] codes = {row.employeeCode(), row.l1Code(), row.l2Code(), row.l3Code()};
            for (int i = 0; i < codes.length; i++) {
                found[i] = codes[i] == null ? null : ids.get(codes[i].strip().toUpperCase());
                if (found[i] == null) {
                    throw new BusinessRuleException("Row " + line + ": unknown or missing employee code");
                }
            }
            apply(cycle, found[0], found[1], found[2], found[3], "Excel import");
        }
        return rows.size();
    }

    private void apply(Row cycle, long employeeId, long l1, long l2, long l3, String reason) {
        long cycleId = cycle.num("cycle_id");
        String subjectDesignation = "DRAFT".equals(cycle.str("status")) ? """
                SELECT COUNT(*) AS n FROM employee e
                JOIN designation d ON d.designation_id = e.designation_id
                WHERE e.employee_id = ? AND d.designation_code = 'DIRECTOR'""" : """
                SELECT COUNT(*) AS n FROM employee_cycle ec
                JOIN designation d ON d.designation_id = ec.designation_id
                WHERE ec.cycle_id = ? AND ec.employee_id = ? AND d.designation_code = 'DIRECTOR'""";
        long directorSubjectCount = "DRAFT".equals(cycle.str("status"))
                ? db.count(subjectDesignation, employeeId)
                : db.count(subjectDesignation, cycleId, employeeId);
        if (directorSubjectCount > 0) {
            throw new BusinessRuleException("The CEO does not receive an appraisal");
        }
        List<Long> chain = List.of(l1, l2, l3);
        if (chain.stream().distinct().count() != 3 || chain.contains(employeeId)) {
            throw new BusinessRuleException("Reviewers must be three different people, not the employee");
        }
        if (db.count("""
                SELECT COUNT(*) AS n
                FROM employee e
                JOIN designation d ON d.designation_id = e.designation_id
                WHERE e.employee_id IN (?, ?) AND d.designation_code = 'DIRECTOR'""", l1, l2) > 0) {
            throw new BusinessRuleException("The CEO can only be assigned as the L3 reviewer");
        }
        for (long reviewer : chain) {
            if (db.count("SELECT COUNT(*) AS n FROM employee WHERE employee_id = ? AND employment_status = 'ACTIVE'",
                    reviewer) == 0) {
                throw new BusinessRuleException("Every reviewer must be an active employee");
            }
        }
        if (db.count("""
                SELECT COUNT(*) AS n
                FROM employee e
                JOIN designation d ON d.designation_id = e.designation_id
                WHERE e.employee_id = ? AND e.employment_status = 'ACTIVE'
                  AND d.designation_code = 'DIRECTOR'""", l3) == 0) {
            throw new BusinessRuleException("The L3 reviewer must be the CEO");
        }
        long userId = currentUser.userId();
        if ("DRAFT".equals(cycle.str("status"))) {
            if (db.count("SELECT COUNT(*) AS n FROM employee WHERE employee_id = ?", employeeId) == 0) {
                throw new ResourceNotFoundException("Employee not found");
            }
            db.update("""
                    INSERT INTO cycle_reviewer_override (cycle_id, employee_id, l1_reviewer_id, l2_reviewer_id,
                        l3_reviewer_id, reason, created_by) VALUES (?, ?, ?, ?, ?, ?, ?)
                    ON DUPLICATE KEY UPDATE l1_reviewer_id = ?, l2_reviewer_id = ?, l3_reviewer_id = ?,
                        reason = ?, modified_at = ?, modified_by = ?""",
                    cycleId, employeeId, l1, l2, l3, reason, userId,
                    l1, l2, l3, reason, LocalDateTime.now(clock), userId);
        } else if ("LAUNCHED".equals(cycle.str("status")) || "RELEASED".equals(cycle.str("status"))) {
            changeRunning(cycleId, employeeId, chain, userId);
        } else {
            throw new BusinessRuleException("Reviewers cannot change after close");
        }
        audit.record("CYCLE", cycleId, "REVIEWERS", userId,
                "employee " + employeeId + " reviewers " + chain + (reason == null ? "" : ": " + reason));
    }

    private void changeRunning(long cycleId, long employeeId, List<Long> chain, long userId) {
        Row ec = db.find("""
                SELECT * FROM employee_cycle
                WHERE cycle_id = ? AND employee_id = ? AND removed_at IS NULL
                  AND progress_status <> 'RELEASED' FOR UPDATE""", cycleId, employeeId)
                .orElseThrow(EmployeeCycles::notFound);
        String[] levels = {"l1", "l2", "l3"};
        for (int i = 0; i < levels.length; i++) {
            if (ec.num(levels[i] + "_reviewer_id") == chain.get(i)) {
                continue;
            }
            String type = levels[i].toUpperCase();
            if (db.count("""
                    SELECT COUNT(*) AS n FROM evaluation
                    WHERE employee_cycle_id = ? AND evaluation_type = ? AND status = 'SUBMITTED'""",
                    ec.num("employee_cycle_id"), type) > 0) {
                throw new BusinessRuleException(type + " is already submitted; reopen it before changing reviewer");
            }
            // The new reviewer starts with an empty draft, not the previous reviewer's notes.
            db.update("""
                    DELETE r FROM evaluation_kpi r JOIN evaluation e ON e.evaluation_id = r.evaluation_id
                    WHERE e.employee_cycle_id = ? AND e.evaluation_type = ?""", ec.num("employee_cycle_id"), type);
            db.update("""
                    UPDATE evaluation SET evaluator_employee_id = ?, overall_comments = NULL,
                        draft_overall_score = NULL, version = version + 1
                    WHERE employee_cycle_id = ? AND evaluation_type = ?""",
                    chain.get(i), ec.num("employee_cycle_id"), type);
            notifications.notify(chain.get(i), "ASSIGNED", "You were assigned as a reviewer",
                    "You are now the " + type + " reviewer for an appraisal.", cycleId, ec.num("employee_cycle_id"),
                    "ASSIGN:" + ec.num("employee_cycle_id") + ":" + type + ":" + LocalDateTime.now(clock));
        }
        db.update("""
                UPDATE employee_cycle SET l1_reviewer_id = ?, l2_reviewer_id = ?, l3_reviewer_id = ?,
                    version = version + 1, modified_at = ?, modified_by = ? WHERE employee_cycle_id = ?""",
                chain.get(0), chain.get(1), chain.get(2), LocalDateTime.now(clock), userId,
                ec.num("employee_cycle_id"));
    }

    private Row cycle(long cycleId, String lock) {
        return db.find("SELECT * FROM performance_cycle WHERE cycle_id = ?" + lock, cycleId)
                .orElseThrow(() -> new ResourceNotFoundException("Cycle not found"));
    }
}

