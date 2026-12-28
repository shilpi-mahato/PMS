package com.pms.performance_management_system.appraisal.service;

import com.pms.performance_management_system.common.Db.Db;
import com.pms.performance_management_system.common.Db.Row;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReportService {

    private static final int EXPORT_BATCH_SIZE = 1000;

    private static final String SCORE_SELECT = """
            SELECT ec.employee_cycle_id, e.employee_code, CONCAT(e.first_name, ' ', e.last_name) AS name,
                   d.department_name, g.designation_name, ec.progress_status, ec.final_rating,
                   MAX(CASE WHEN v.evaluation_type = 'SELF' THEN v.overall_score END) AS self_score,
                   MAX(CASE WHEN v.evaluation_type = 'L1' THEN v.overall_score END) AS l1_score,
                   MAX(CASE WHEN v.evaluation_type = 'L2' THEN v.overall_score END) AS l2_score,
                   MAX(CASE WHEN v.evaluation_type = 'L3' THEN v.overall_score END) AS l3_score
            FROM employee_cycle ec
            JOIN employee e ON e.employee_id = ec.employee_id
            JOIN department d ON d.department_id = ec.department_id
            JOIN designation g ON g.designation_id = ec.designation_id
            LEFT JOIN evaluation v ON v.employee_cycle_id = ec.employee_cycle_id AND v.status = 'SUBMITTED'
            WHERE ec.cycle_id = ? AND ec.removed_at IS NULL
              AND (? IS NULL OR ec.department_id = ?) AND (? IS NULL OR ec.designation_id = ?)
              AND (e.employee_code LIKE ? ESCAPE '!'
                   OR CONCAT(e.first_name, ' ', e.last_name) LIKE ? ESCAPE '!')
            """;

    private static final String SCORE_GROUP_BY = """
            GROUP BY ec.employee_cycle_id, e.employee_code, e.first_name, e.last_name, d.department_name,
                     g.designation_name, ec.progress_status, ec.final_rating
            """;

    public record Score(long employeeCycleId, String employeeCode, String employeeName, String department,
                        String designation, String progress, BigDecimal self, BigDecimal l1, BigDecimal l2,
                        BigDecimal l3, BigDecimal finalRating) {
    }

    private final Db db;

    /** departmentId and designationId are optional filters. */
    public List<Score> scores(long cycleId, Long departmentId, Long designationId, String query,
                              int limit, long offset) {
        String like = likePattern(query);
        return db.list(SCORE_SELECT + SCORE_GROUP_BY + " ORDER BY e.employee_code LIMIT ? OFFSET ?",
                        cycleId, departmentId, departmentId, designationId, designationId, like, like, limit, offset)
                .stream().map(ReportService::score).toList();
    }

    public void streamScores(long cycleId, Long departmentId, Long designationId, String query,
                             long rowLimit, Consumer<Score> consumer) {
        String like = likePattern(query);
        String lastEmployeeCode = null;
        long remaining = rowLimit;
        while (remaining > 0) {
            int batchSize = (int) Math.min(EXPORT_BATCH_SIZE, remaining);
            String cursor = lastEmployeeCode == null ? "" : " AND e.employee_code > ?";
            Object[] args = lastEmployeeCode == null
                    ? new Object[]{cycleId, departmentId, departmentId, designationId, designationId,
                    like, like, batchSize}
                    : new Object[]{cycleId, departmentId, departmentId, designationId, designationId,
                    like, like, lastEmployeeCode, batchSize};
            List<Score> batch = db.list(SCORE_SELECT + cursor + SCORE_GROUP_BY
                            + " ORDER BY e.employee_code LIMIT ?", args)
                    .stream().map(ReportService::score).toList();
            batch.forEach(consumer);
            remaining -= batch.size();
            if (batch.size() < batchSize) {
                break;
            }
            lastEmployeeCode = batch.get(batch.size() - 1).employeeCode();
        }
    }

    public long scoreCount(long cycleId, Long departmentId, Long designationId, String query) {
        String like = likePattern(query);
        return db.count("""
                SELECT COUNT(*) AS n FROM employee_cycle ec
                JOIN employee e ON e.employee_id = ec.employee_id
                WHERE ec.cycle_id = ? AND ec.removed_at IS NULL
                  AND (? IS NULL OR ec.department_id = ?) AND (? IS NULL OR ec.designation_id = ?)
                  AND (e.employee_code LIKE ? ESCAPE '!'
                       OR CONCAT(e.first_name, ' ', e.last_name) LIKE ? ESCAPE '!')
                """, cycleId, departmentId, departmentId, designationId, designationId, like, like);
    }

    /** Number of employees per rounded final rating. */
    public Map<Integer, Long> distribution(long cycleId, Long departmentId, Long designationId, String query) {
        Map<Integer, Long> result = new TreeMap<>();
        String like = likePattern(query);
        for (int rating = 1; rating <= 5; rating++) {
            result.put(rating, 0L);
        }
        db.list("""
                SELECT ec.final_rating FROM employee_cycle ec
                JOIN employee e ON e.employee_id = ec.employee_id
                WHERE ec.cycle_id = ? AND ec.removed_at IS NULL AND ec.final_rating IS NOT NULL
                  AND (? IS NULL OR ec.department_id = ?) AND (? IS NULL OR ec.designation_id = ?)
                  AND (e.employee_code LIKE ? ESCAPE '!'
                       OR CONCAT(e.first_name, ' ', e.last_name) LIKE ? ESCAPE '!')
                """, cycleId, departmentId, departmentId, designationId, designationId, like, like)
                .forEach(r -> result.merge(r.dec("final_rating").setScale(0, RoundingMode.HALF_UP).intValue(),
                        1L, Long::sum));
        return result;
    }

    private static Score score(Row r) {
        return new Score(r.num("employee_cycle_id"), r.str("employee_code"), r.str("name"),
                r.str("department_name"), r.str("designation_name"), r.str("progress_status"),
                r.dec("self_score"), r.dec("l1_score"), r.dec("l2_score"), r.dec("l3_score"),
                r.dec("final_rating"));
    }

    private static String likePattern(String query) {
        String value = query == null ? "" : query.strip();
        return "%" + value.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
    }
}
