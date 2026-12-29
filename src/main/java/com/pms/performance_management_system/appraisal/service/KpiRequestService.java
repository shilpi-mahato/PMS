package com.pms.performance_management_system.appraisal.service;


import com.pms.performance_management_system.common.audit.AuditLog;
import com.pms.performance_management_system.common.Db.Db;
import com.pms.performance_management_system.common.Db.Row;
import com.pms.performance_management_system.common.exception_handling.BusinessRuleException;
import com.pms.performance_management_system.common.security.CurrentUser;
import com.pms.performance_management_system.kpi_management.dto.ItemRequest;
import com.pms.performance_management_system.kpi_management.dto.ItemResponse;
import com.pms.performance_management_system.kpi_management.service.KpiLibraryService;
import com.pms.performance_management_system.notification.NotificationService;
import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.HashMap;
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

    public record CategoryOption(long id, String name) {
    }

    public record CustomRequest(long id, long employeeCycleId, String cycleName, String employeeCode,
                                String employeeName, String proposedName, String proposedDescription,
                                String suggestedCategory, String measurementCriteria, String justification,
                                String status, String reviewComment, Long kpiId, String resolvedCategory,
                                List<CategoryOption> availableCategories) {
    }

    public record CustomSubmission(String proposedName, String description, String suggestedCategory,
                                   String measurementCriteria, String justification) {
    }

    private final Db db;
    private final EmployeeCycles employeeCycles;
    private final CurrentUser currentUser;
    private final NotificationService notifications;
    private final AuditLog audit;
    private final Clock clock;
    private final KpiLibraryService kpiLibrary;

    private static final String CUSTOM_REQUEST_SELECT = """
            SELECT q.kpi_request_id, q.employee_cycle_id, q.proposed_name, q.proposed_description,
                   q.suggested_category, q.measurement_criteria, q.reason, q.status, q.review_comment,
                   q.kpi_id, ec.department_id, c.cycle_name, e.employee_code,
                   CONCAT(e.first_name, ' ', e.last_name) AS employee_name,
                   resolved_category.category_name AS resolved_category
            FROM kpi_request q
            JOIN employee_cycle ec ON ec.employee_cycle_id = q.employee_cycle_id
            JOIN performance_cycle c ON c.cycle_id = ec.cycle_id
            JOIN employee e ON e.employee_id = ec.employee_id
            LEFT JOIN kpi resolved_kpi ON resolved_kpi.kpi_id = q.kpi_id
            LEFT JOIN kpi_category resolved_category ON resolved_category.category_id = resolved_kpi.category_id
            """;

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

    @Transactional(readOnly = true)
    public List<CategoryOption> customCategories(long employeeCycleId) {
        Row ec = employeeCycles.get(employeeCycleId);
        own(ec);
        return activeCategories(ec.num("department_id"));
    }

    @Transactional(readOnly = true)
    public List<CustomRequest> customRequests(long employeeCycleId) {
        own(employeeCycles.get(employeeCycleId));
        return db.list(CUSTOM_REQUEST_SELECT + """
                WHERE q.employee_cycle_id = ? AND q.request_type = 'CUSTOM'
                ORDER BY q.requested_at DESC, q.kpi_request_id DESC
                """, employeeCycleId)
                .stream()
                .map(row -> toCustomRequest(row, List.of()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CustomRequest> pendingCustomRequests() {
        List<Row> rows = db.list(CUSTOM_REQUEST_SELECT + """
                WHERE q.request_type = 'CUSTOM' AND q.status = 'PENDING'
                ORDER BY q.requested_at, q.kpi_request_id
                """);
        if (rows.isEmpty()) {
            return List.of();
        }
        Map<Long, List<CategoryOption>> categoriesByDepartment = new HashMap<>();
        db.list("""
                SELECT c.category_id, c.department_id, c.category_name
                FROM kpi_category c
                JOIN department d ON d.department_id = c.department_id
                WHERE c.is_active = TRUE AND d.is_active = TRUE
                ORDER BY c.category_name
                """).forEach(row -> categoriesByDepartment
                .computeIfAbsent(row.num("department_id"), ignored -> new java.util.ArrayList<>())
                .add(new CategoryOption(row.num("category_id"), row.str("category_name"))));
        return rows.stream()
                .map(row -> toCustomRequest(
                        row, categoriesByDepartment.getOrDefault(
                                row.num("department_id"), List.<CategoryOption>of())))
                .toList();
    }

    public long submitCustom(long employeeCycleId, CustomSubmission submission) {
        Row ec = employeeCycles.lock(employeeCycleId);
        own(ec);
        requireGoalSetting(ec);
        String proposedName = required(submission.proposedName(), "Proposed KPI name");
        String description = required(submission.description(), "Description");
        String suggestedCategory = required(submission.suggestedCategory(), "Suggested category");
        String measurementCriteria = required(submission.measurementCriteria(), "Measurement criteria");
        String justification = required(submission.justification(), "Justification");
        String normalizedName = normalizeKpiName(proposedName);
        boolean duplicatePending = db.list("""
                SELECT proposed_name FROM kpi_request
                WHERE employee_cycle_id = ? AND request_type = 'CUSTOM' AND status = 'PENDING'
                FOR UPDATE
                """, employeeCycleId).stream()
                .map(row -> normalizeKpiName(row.str("proposed_name")))
                .anyMatch(normalizedName::equals);
        if (duplicatePending) {
            throw new BusinessRuleException(
                    "A substantially identical custom KPI request is already pending for this cycle");
        }
        long userId = currentUser.userId();
        long requestId = db.insert("""
                INSERT INTO kpi_request (
                    employee_cycle_id, request_type, proposed_name, proposed_description,
                    suggested_category, measurement_criteria, reason, created_by
                ) VALUES (?, 'CUSTOM', ?, ?, ?, ?, ?, ?)
                """, employeeCycleId, proposedName, description, suggestedCategory,
                measurementCriteria, justification, userId);
        audit.record("KPI_REQUEST", requestId, "CREATE_CUSTOM", userId, proposedName);
        notifications.notifyHr("CUSTOM_KPI_REQUEST", "Custom KPI request submitted",
                ec.str("employee_name") + " requested a custom KPI: " + proposedName,
                ec.num("cycle_id"), employeeCycleId, "CUSTOM_KPI_REQUEST:" + requestId);
        return requestId;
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
                WHERE ec.l1_reviewer_id = ? AND q.request_type = 'EXISTING' AND q.status = 'PENDING'
                ORDER BY q.kpi_request_id""",
                        currentUser.employeeId())
                .stream()
                .map(r -> new Request(r.num("kpi_request_id"), r.num("employee_cycle_id"), r.str("employee_name"),
                        r.str("kpi_name"), r.str("reason"), r.str("status"), r.str("review_comment"),
                        r.str("category_name"), r.dec("category_weightage")))
                .toList();
    }

    public void decide(long requestId, boolean approve, String comment) {
        long employeeCycleId = db.find("""
                SELECT employee_cycle_id FROM kpi_request
                WHERE kpi_request_id = ? AND request_type = 'EXISTING'
                """, requestId).orElseThrow(EmployeeCycles::notFound).num("employee_cycle_id");
        Row ec = employeeCycles.lock(employeeCycleId);
        if (ec.num("l1_reviewer_id") != currentUser.employeeId() || ec.date("removed_at") != null) {
            throw EmployeeCycles.notFound();
        }
        requireGoalSetting(ec);
        Row request = db.find("""
                SELECT * FROM kpi_request
                WHERE kpi_request_id = ? AND request_type = 'EXISTING'
                FOR UPDATE
                """, requestId).orElseThrow(EmployeeCycles::notFound);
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

    public void decideCustom(long requestId, boolean approve, Long categoryId, String comment) {
        long employeeCycleId = db.find("""
                SELECT employee_cycle_id FROM kpi_request
                WHERE kpi_request_id = ? AND request_type = 'CUSTOM'
                """, requestId).orElseThrow(EmployeeCycles::notFound).num("employee_cycle_id");
        Row ec = employeeCycles.lock(employeeCycleId);
        Row request = db.find("""
                SELECT * FROM kpi_request
                WHERE kpi_request_id = ? AND request_type = 'CUSTOM'
                FOR UPDATE
                """, requestId).orElseThrow(EmployeeCycles::notFound);
        if (!"PENDING".equals(request.str("status"))) {
            throw new BusinessRuleException("This custom KPI request was already decided");
        }

        Long kpiId = null;
        if (approve) {
            if (categoryId == null) {
                throw new BusinessRuleException("Select an active category before approving this request");
            }
            if (ec.date("removed_at") != null || !"LAUNCHED".equals(ec.str("cycle_status"))
                    || !"NOT_STARTED".equals(ec.str("progress_status"))
                    || LocalDate.now(clock).isAfter(ec.date("self_review_end"))) {
                throw new BusinessRuleException(
                        "This appraisal is no longer eligible for a custom KPI addition");
            }
            kpiId = findOrCreateCustomKpi(ec, request, categoryId);
            addCustomKpiSnapshot(ec, request, kpiId, currentUser.userId());
        }

        long userId = currentUser.userId();
        LocalDateTime now = LocalDateTime.now(clock);
        int updated = db.update("""
                UPDATE kpi_request
                SET status = ?, kpi_id = ?, reviewed_by = ?, reviewed_at = ?, review_comment = ?,
                    modified_at = ?, modified_by = ?
                WHERE kpi_request_id = ? AND request_type = 'CUSTOM' AND status = 'PENDING'
                """, approve ? "APPROVED" : "REJECTED", kpiId, userId, now, required(comment, "Review comment"),
                now, userId, requestId);
        if (updated != 1) {
            throw new BusinessRuleException("This custom KPI request was already decided");
        }
        audit.record("KPI_REQUEST", requestId, approve ? "APPROVE_CUSTOM" : "REJECT_CUSTOM",
                userId, comment.strip());
        notifications.notify(ec.num("employee_id"), "CUSTOM_KPI_DECISION",
                "Your custom KPI request was " + (approve ? "approved" : "rejected"),
                approve ? "The approved KPI has been added to your current appraisal."
                        : "HR reviewed your custom KPI request and provided a comment.",
                ec.num("cycle_id"), employeeCycleId, "CUSTOM_KPI_DECISION:" + requestId);
    }

    private long findOrCreateCustomKpi(Row ec, Row request, long requestedCategoryId) {
        long departmentId = ec.num("department_id");
        db.find("""
                SELECT department_id FROM department
                WHERE department_id = ? AND is_active = TRUE
                FOR UPDATE
                """, departmentId).orElseThrow(() ->
                new BusinessRuleException("The employee department is no longer active"));
        db.find("""
                SELECT category_id, category_name
                FROM kpi_category
                WHERE category_id = ? AND department_id = ? AND is_active = TRUE
                FOR UPDATE
                """, requestedCategoryId, departmentId).orElseThrow(() ->
                new BusinessRuleException("Select an active category from the employee's department"));

        String normalizedName = normalizeKpiName(request.str("proposed_name"));
        List<Row> equivalentKpis = db.list("""
                SELECT k.kpi_id, k.category_id, k.kpi_name, k.is_active AS kpi_active,
                       c.category_name, c.is_active AS category_active
                FROM kpi k
                JOIN kpi_category c ON c.category_id = k.category_id
                WHERE c.department_id = ?
                FOR UPDATE
                """, departmentId);
        Row equivalent = equivalentKpis.stream()
                .filter(row -> normalizedName.equals(normalizeKpiName(row.str("kpi_name"))))
                .findFirst().orElse(null);
        if (equivalent != null) {
            if (equivalent.num("category_id") != requestedCategoryId) {
                throw new BusinessRuleException(
                        "An equivalent KPI already exists in " + equivalent.str("category_name")
                                + "; select that category to reuse it");
            }
            if (!Boolean.TRUE.equals(equivalent.bool("kpi_active"))
                    || !Boolean.TRUE.equals(equivalent.bool("category_active"))) {
                throw new BusinessRuleException(
                        "The equivalent KPI or its category is inactive; reactivate it before approval");
            }
            return equivalent.num("kpi_id");
        }

        ItemResponse created = kpiLibrary.createKpi(requestedCategoryId,
                new ItemRequest(request.str("proposed_name"), request.str("proposed_description"), null));
        return created.id();
    }

    private void addCustomKpiSnapshot(Row ec, Row request, long kpiId, long userId) {
        long employeeCycleId = ec.num("employee_cycle_id");
        if (db.count("""
                SELECT COUNT(*) AS n FROM employee_cycle_kpi
                WHERE employee_cycle_id = ? AND kpi_id = ?
                """, employeeCycleId, kpiId) > 0) {
            return;
        }
        int inserted = db.update("""
                INSERT INTO employee_cycle_kpi (
                    employee_cycle_id, category_id, kpi_id, category_name_snapshot, kpi_name_snapshot,
                    kpi_description_snapshot, target_description_snapshot, category_weightage_snapshot,
                    source_type, display_order, created_by
                )
                SELECT ?, k.category_id, k.kpi_id, c.category_name, k.kpi_name, k.description, ?,
                       COALESCE((
                           SELECT MAX(standard.category_weightage_snapshot)
                           FROM employee_cycle_kpi standard
                           WHERE standard.employee_cycle_id = ?
                             AND standard.category_id = k.category_id
                             AND standard.source_type = 'STANDARD'
                       ), 0),
                       'ADDITIONAL',
                       1000 + (
                           SELECT COUNT(*) FROM employee_cycle_kpi additional
                           WHERE additional.employee_cycle_id = ?
                             AND additional.source_type = 'ADDITIONAL'
                       ),
                       ?
                FROM kpi k
                JOIN kpi_category c ON c.category_id = k.category_id
                WHERE k.kpi_id = ? AND c.department_id = ?
                  AND k.is_active = TRUE AND c.is_active = TRUE
                """, employeeCycleId, request.str("measurement_criteria"), employeeCycleId,
                employeeCycleId, userId, kpiId, ec.num("department_id"));
        if (inserted != 1) {
            throw new BusinessRuleException("The approved KPI could not be added to this appraisal");
        }
    }

    private List<CategoryOption> activeCategories(long departmentId) {
        return db.list("""
                SELECT c.category_id, c.category_name
                FROM kpi_category c
                JOIN department d ON d.department_id = c.department_id
                WHERE c.department_id = ? AND c.is_active = TRUE AND d.is_active = TRUE
                ORDER BY c.category_name
                """, departmentId).stream()
                .map(row -> new CategoryOption(row.num("category_id"), row.str("category_name")))
                .toList();
    }

    private static CustomRequest toCustomRequest(Row row, List<CategoryOption> categories) {
        return new CustomRequest(row.num("kpi_request_id"), row.num("employee_cycle_id"),
                row.str("cycle_name"), row.str("employee_code"), row.str("employee_name"),
                row.str("proposed_name"), row.str("proposed_description"), row.str("suggested_category"),
                row.str("measurement_criteria"), row.str("reason"), row.str("status"),
                row.str("review_comment"), row.id("kpi_id"), row.str("resolved_category"), categories);
    }

    private static String required(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new BusinessRuleException(field + " is required");
        }
        return value.strip();
    }

    private static String normalizeKpiName(String value) {
        return Normalizer.normalize(value == null ? "" : value, Normalizer.Form.NFKC)
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^\\p{L}\\p{N}]+", "");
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

