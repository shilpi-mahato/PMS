package com.pms.performance_management_system.appraisal.service;


import com.pms.performance_management_system.common.audit.AuditLog;
import com.pms.performance_management_system.common.Db.Db;
import com.pms.performance_management_system.common.Db.Row;
import com.pms.performance_management_system.common.exception_handling.BusinessRuleException;
import com.pms.performance_management_system.common.exception_handling.ConflictException;
import com.pms.performance_management_system.common.exception_handling.ResourceNotFoundException;
import com.pms.performance_management_system.common.security.CurrentUser;
import com.pms.performance_management_system.notification.NotificationService;
import com.pms.performance_management_system.performance_cycle_management.entity.CycleSchedule;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(isolation = Isolation.READ_COMMITTED)
@Slf4j
public class LaunchService {

    public record Person(long employeeId, String code, String name, long departmentId, long designationId,
                         Long l1, Long l2, Long l3) {
    }

    public record Issue(long employeeId, String code, String name, String reason) {
    }

    public record Plan(List<Person> included, List<Issue> skipped, List<Issue> errors) {
    }

    private static final int MIN_TENURE_DAYS = 90;

    private final Db db;
    private final CurrentUser currentUser;
    private final NotificationService notifications;
    private final AuditLog audit;
    private final Clock clock;

    @Transactional(readOnly = true)
    public Plan preview(long cycleId) {
        return plan(cycle(cycleId, ""), "");
    }

    public Plan launch(long cycleId) {
        db.list("SELECT cycle_id FROM performance_cycle ORDER BY cycle_id FOR UPDATE");
        Row cycle = cycle(cycleId, "");
        if (!"DRAFT".equals(cycle.str("status"))) {
            throw new BusinessRuleException("Only a draft cycle can be launched");
        }
        CycleSchedule schedule = schedule(cycle);
        String scheduleProblem = schedule.problem(LocalDate.now(clock));
        if (scheduleProblem != null) {
            throw new BusinessRuleException(scheduleProblem);
        }
        if (db.count("""
                SELECT COUNT(*) AS n FROM performance_cycle
                WHERE cycle_id <> ? AND review_period_start <= ? AND review_period_end >= ?""",
                cycleId, schedule.periodEnd(), schedule.periodStart()) > 0) {
            throw new ConflictException("The period overlaps another cycle.");
        }
        // Mapping and library edits lock the department row, so this freezes them until commit.
        db.list("SELECT department_id FROM department ORDER BY department_id FOR UPDATE");

        Plan plan = plan(cycle, " FOR SHARE");
        if (!plan.errors().isEmpty()) {
            Issue first = plan.errors().get(0);
            throw new BusinessRuleException("Launch blocked by " + plan.errors().size() + " error(s), e.g. "
                    + first.code() + ": " + first.reason() + ". See the launch preview.");
        }
        if (plan.included().isEmpty()) {
            throw new BusinessRuleException("No employee is eligible for this cycle");
        }

        long userId = currentUser.userId();
        for (Person p : plan.included()) {
            long employeeCycleId = db.insert("""
                    INSERT INTO employee_cycle (cycle_id, employee_id, department_id, designation_id,
                        l1_reviewer_id, l2_reviewer_id, l3_reviewer_id, goal_setting_completed, created_by)
                    VALUES (?, ?, ?, ?, ?, ?, ?, FALSE, ?)""",
                    cycleId, p.employeeId(), p.departmentId(), p.designationId(), p.l1(), p.l2(), p.l3(), userId);
            copyKpis(employeeCycleId, p.designationId(), userId);
            notifications.notify(p.employeeId(), "CYCLE_LAUNCHED", "Your appraisal has started",
                    cycle.str("cycle_name") + " is open. Submit your self review by "
                            + cycle.date("self_review_end") + ".",
                    cycleId, employeeCycleId, "LAUNCH:" + employeeCycleId);
        }
        for (Issue s : plan.skipped()) {
            db.update("INSERT INTO cycle_skipped_employee (cycle_id, employee_id, reason, created_by) VALUES (?, ?, ?, ?)",
                    cycleId, s.employeeId(), s.reason(), userId);
        }
        db.update("""
                UPDATE performance_cycle SET status = 'LAUNCHED', launched_at = ?, version = version + 1,
                    modified_at = ?, modified_by = ? WHERE cycle_id = ?""",
                LocalDateTime.now(clock), LocalDateTime.now(clock), userId, cycleId);
        audit.record("CYCLE", cycleId, "LAUNCH", userId, plan.included().size() + " employees");
        log.info("Performance cycle launched cycleId={} included={} skipped={} modifiedBy={}",
                cycleId, plan.included().size(), plan.skipped().size(), userId);
        return plan;
    }

    private Row cycle(long id, String lock) {
        return db.find("SELECT * FROM performance_cycle WHERE cycle_id = ?" + lock, id)
                .orElseThrow(() -> new ResourceNotFoundException("Cycle not found"));
    }

    private static CycleSchedule schedule(Row cycle) {
        return new CycleSchedule(
                cycle.date("review_period_start"),
                cycle.date("review_period_end"),
                cycle.date("goal_setting_end"),
                cycle.date("self_review_end"),
                cycle.date("l1_review_end"),
                cycle.date("l2_review_end"),
                cycle.date("l3_review_end"));
    }

    private Plan plan(Row cycle, String lock) {
        LocalDate latestJoining = cycle.date("review_period_end").minusDays(MIN_TENURE_DAYS);
        List<Row> employees = db.list("""
                SELECT e.employee_id, e.employee_code, CONCAT(e.first_name, ' ', e.last_name) AS name,
                       e.department_id, e.designation_id, e.date_of_joining,
                       COALESCE(o.l1_reviewer_id, e.manager_id) AS l1,
                       COALESCE(o.l2_reviewer_id, m.manager_id) AS l2,
                       o.l3_reviewer_id AS l3
                FROM employee e
                JOIN designation d ON d.designation_id = e.designation_id
                LEFT JOIN employee m ON m.employee_id = e.manager_id
                LEFT JOIN cycle_reviewer_override o ON o.employee_id = e.employee_id AND o.cycle_id = ?
                WHERE e.employment_status = 'ACTIVE' AND e.is_appraisal_exempt = FALSE
                  AND d.designation_code <> 'DIRECTOR'
                ORDER BY e.employee_code""" + lock, cycle.id("cycle_id"));
        Map<Long, Boolean> active = new HashMap<>();
        Set<Long> directors = new HashSet<>();
        Set<Long> activeDirectors = new HashSet<>();
        db.list("""
                SELECT e.employee_id, e.employment_status, d.designation_code
                FROM employee e
                LEFT JOIN designation d ON d.designation_id = e.designation_id""")
                .forEach(r -> {
                    long employeeId = r.num("employee_id");
                    active.put(employeeId, "ACTIVE".equals(r.str("employment_status")));
                    if ("DIRECTOR".equals(r.str("designation_code"))) {
                        directors.add(employeeId);
                        if ("ACTIVE".equals(r.str("employment_status"))) {
                            activeDirectors.add(employeeId);
                        }
                    }
                });
        Long defaultL3 = activeDirectors.size() == 1 ? activeDirectors.iterator().next() : null;

        Map<Long, String> mappingProblems = new HashMap<>();
        Plan plan = new Plan(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        for (Row e : employees) {
            Long l3 = e.id("l3") == null ? defaultL3 : e.id("l3");
            Person p = new Person(e.num("employee_id"), e.str("employee_code"), e.str("name"),
                    e.num("department_id"), e.num("designation_id"), e.id("l1"), e.id("l2"), l3);
            if (e.date("date_of_joining").isAfter(latestJoining)) {
                plan.skipped().add(issue(p, "Joined less than " + MIN_TENURE_DAYS + " days before cycle end"));
                continue;
            }
            String problem = activeDirectors.size() == 1
                    ? reviewerProblem(p, active, directors)
                    : "Exactly one active CEO must be available as the L3 reviewer";
            if (problem == null) {
                problem = mappingProblems.computeIfAbsent(p.designationId(), this::mappingProblem);
                problem = problem.isEmpty() ? null : problem;
            }
            if (problem == null) {
                plan.included().add(p);
            } else {
                plan.errors().add(issue(p, problem));
            }
        }
        return plan;
    }

    private static Issue issue(Person p, String reason) {
        return new Issue(p.employeeId(), p.code(), p.name(), reason);
    }

    static String reviewerProblem(Person p, Map<Long, Boolean> active, Set<Long> directors) {
        List<Long> chain = java.util.Arrays.asList(p.l1(), p.l2(), p.l3());
        if (chain.stream().anyMatch(Objects::isNull)) {
            return "L1, L2 and L3 reviewers are all required";
        }
        if (directors.contains(p.l1()) || directors.contains(p.l2())) {
            return "The CEO can only be assigned as the L3 reviewer";
        }
        if (chain.stream().distinct().count() != 3 || chain.contains(p.employeeId())) {
            return "Reviewers must be three different people, not the employee";
        }
        if (!chain.stream().allMatch(id -> active.getOrDefault(id, false))) {
            return "A reviewer is inactive";
        }
        return directors.contains(p.l3()) ? null : "The L3 reviewer must be the CEO";
    }

    /** Returns an empty string when the designation mapping can be launched. */
    private String mappingProblem(long designationId) {
        List<Row> categories = db.list("""
                SELECT dc.weightage, COUNT(k.kpi_id) AS kpis
                FROM designation_category dc
                JOIN kpi_category c ON c.category_id = dc.category_id AND c.is_active = TRUE
                LEFT JOIN designation_kpi dk ON dk.designation_category_id = dc.designation_category_id
                                            AND dk.is_active = TRUE
                LEFT JOIN kpi k ON k.kpi_id = dk.kpi_id AND k.is_active = TRUE
                WHERE dc.designation_id = ? AND dc.is_active = TRUE
                GROUP BY dc.designation_category_id, dc.weightage""", designationId);
        BigDecimal total = categories.stream().map(r -> r.dec("weightage")).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (total.compareTo(BigDecimal.valueOf(100)) != 0) {
            return "Designation mapping is missing or does not total 100%";
        }
        return categories.stream().anyMatch(r -> r.num("kpis") == 0) ? "A mapped category has no active KPI" : "";
    }

    private void copyKpis(long employeeCycleId, long designationId, long userId) {
        db.update("""
                INSERT INTO employee_cycle_kpi (employee_cycle_id, category_id, kpi_id, category_name_snapshot,
                    kpi_name_snapshot, kpi_description_snapshot, target_description_snapshot,
                    category_weightage_snapshot, display_order, created_by)
                SELECT ?, c.category_id, k.kpi_id, c.category_name, k.kpi_name, k.description,
                       dk.target_description, dc.weightage,
                       ROW_NUMBER() OVER (ORDER BY c.category_name, k.kpi_name), ?
                FROM designation_category dc
                JOIN kpi_category c ON c.category_id = dc.category_id AND c.is_active = TRUE
                JOIN designation_kpi dk ON dk.designation_category_id = dc.designation_category_id
                                       AND dk.is_active = TRUE
                JOIN kpi k ON k.kpi_id = dk.kpi_id AND k.is_active = TRUE
                WHERE dc.designation_id = ? AND dc.is_active = TRUE""", employeeCycleId, userId, designationId);
    }
}

