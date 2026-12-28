package com.pms.performance_management_system.appraisal.service;

import com.pms.performance_management_system.common.Db.Db;
import com.pms.performance_management_system.common.Db.Row;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ReleaseReadiness {

    public record IncompleteEmployee(String employeeCode, List<String> pendingStages) {
    }

    private record RequiredStage(String label, String statusColumn, String scoreColumn) {
    }

    private static final List<RequiredStage> REQUIRED_STAGES = List.of(
            new RequiredStage("Self Review", "self_status", "self_score"),
            new RequiredStage("L1 Review", "l1_status", "l1_score"),
            new RequiredStage("L2 Review", "l2_status", "l2_score"),
            new RequiredStage("L3 Review", "l3_status", "l3_score")
    );

    private final Db db;

    public Map<Long, List<IncompleteEmployee>> incompleteByCycleIds(List<Long> cycleIds) {
        if (cycleIds.isEmpty()) {
            return Map.of();
        }

        String placeholders = String.join(", ", java.util.Collections.nCopies(cycleIds.size(), "?"));
        List<Row> rows = db.list("""
                SELECT ec.cycle_id, ec.employee_cycle_id, ec.progress_status, ec.final_rating,
                       e.employee_code,
                       self_eval.status AS self_status, self_eval.overall_score AS self_score,
                       l1_eval.status AS l1_status, l1_eval.overall_score AS l1_score,
                       l2_eval.status AS l2_status, l2_eval.overall_score AS l2_score,
                       l3_eval.status AS l3_status, l3_eval.overall_score AS l3_score
                FROM employee_cycle ec
                JOIN employee e ON e.employee_id = ec.employee_id
                LEFT JOIN evaluation self_eval
                    ON self_eval.employee_cycle_id = ec.employee_cycle_id
                    AND self_eval.evaluation_type = 'SELF'
                LEFT JOIN evaluation l1_eval
                    ON l1_eval.employee_cycle_id = ec.employee_cycle_id
                    AND l1_eval.evaluation_type = 'L1'
                LEFT JOIN evaluation l2_eval
                    ON l2_eval.employee_cycle_id = ec.employee_cycle_id
                    AND l2_eval.evaluation_type = 'L2'
                LEFT JOIN evaluation l3_eval
                    ON l3_eval.employee_cycle_id = ec.employee_cycle_id
                    AND l3_eval.evaluation_type = 'L3'
                WHERE ec.removed_at IS NULL AND ec.cycle_id IN (%s)
                ORDER BY ec.cycle_id, e.employee_code
                """.formatted(placeholders), cycleIds.toArray());

        Map<Long, List<IncompleteEmployee>> incomplete = new LinkedHashMap<>();
        for (Row row : rows) {
            List<String> pendingStages = new ArrayList<>();
            for (RequiredStage stage : REQUIRED_STAGES) {
                String status = row.str(stage.statusColumn());
                BigDecimal score = row.dec(stage.scoreColumn());
                if (!"SUBMITTED".equals(status)) {
                    pendingStages.add(stage.label() + " (" + statusLabel(status) + ")");
                } else if (!validScore(score)) {
                    pendingStages.add(stage.label() + " (invalid score)");
                }
            }
            if (!"L3_SUBMITTED".equals(row.str("progress_status"))
                    && !"RELEASED".equals(row.str("progress_status"))) {
                pendingStages.add("Final rating (not finalized)");
            } else if (!validScore(row.dec("final_rating"))) {
                pendingStages.add("Final rating (invalid score)");
            } else if (row.dec("l3_score") == null
                    || row.dec("final_rating").compareTo(row.dec("l3_score")) != 0) {
                pendingStages.add("Final rating (does not match L3 score)");
            }
            if (!pendingStages.isEmpty()) {
                incomplete.computeIfAbsent(row.num("cycle_id"), ignored -> new ArrayList<>())
                        .add(new IncompleteEmployee(row.str("employee_code"), List.copyOf(pendingStages)));
            }
        }
        return incomplete;
    }

    private static String statusLabel(String status) {
        if (status == null) {
            return "missing";
        }
        return switch (status) {
            case "DRAFT" -> "not submitted";
            case "MISSED" -> "missed";
            default -> "status " + status;
        };
    }

    private static boolean validScore(BigDecimal score) {
        return score != null
                && score.compareTo(BigDecimal.ONE) >= 0
                && score.compareTo(BigDecimal.valueOf(5)) <= 0;
    }
}
