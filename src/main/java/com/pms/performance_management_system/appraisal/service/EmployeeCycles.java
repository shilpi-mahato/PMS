package com.pms.performance_management_system.appraisal.service;


import com.pms.performance_management_system.appraisal.domain.Stage;
import com.pms.performance_management_system.common.Db.Db;
import com.pms.performance_management_system.common.Db.Row;
import com.pms.performance_management_system.common.exception_handling.ResourceNotFoundException;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Single place for row locking. Lock order is always: performance_cycle, then employee_cycle.
 * Employee actions share the cycle row; HR actions (release, extend, close) lock it exclusively.
 */
@Component
@RequiredArgsConstructor
public class EmployeeCycles {

    private final Db db;

    /** Must be called inside a transaction. Returns employee_cycle joined with its cycle. */
    public Row lock(long employeeCycleId) {
        long cycleId = db.find("SELECT cycle_id FROM employee_cycle WHERE employee_cycle_id = ?", employeeCycleId)
                .orElseThrow(EmployeeCycles::notFound).num("cycle_id");
        db.list("SELECT cycle_id FROM performance_cycle WHERE cycle_id = ? FOR SHARE", cycleId);
        db.list("SELECT employee_cycle_id FROM employee_cycle WHERE employee_cycle_id = ? FOR UPDATE",
                employeeCycleId);
        return get(employeeCycleId);
    }

    public Row get(long employeeCycleId) {
        return db.find("""
                SELECT ec.*, c.status AS cycle_status, c.cycle_name, c.goal_setting_end, c.self_review_end,
                       c.l1_review_end, c.l2_review_end, c.l3_review_end,
                       e.employee_code, e.employment_status,
                       CONCAT(e.first_name, ' ', e.last_name) AS employee_name
                FROM employee_cycle ec
                JOIN performance_cycle c ON c.cycle_id = ec.cycle_id
                JOIN employee e ON e.employee_id = ec.employee_id
                WHERE ec.employee_cycle_id = ?""", employeeCycleId)
                .orElseThrow(EmployeeCycles::notFound);
    }

    /** The stage deadline, or the later date HR gave when reopening it. */
    public LocalDate dueDate(Row ec, Stage stage) {
        return db.find("""
                SELECT due_date_override FROM evaluation
                WHERE employee_cycle_id = ? AND evaluation_type = ?""", ec.id("employee_cycle_id"), stage.name())
                .map(r -> r.date("due_date_override"))
                .filter(date -> date != null)
                .orElse(ec.date(stage.deadlineColumn));
    }

    static ResourceNotFoundException notFound() {
        return new ResourceNotFoundException("Appraisal not found");
    }
}

