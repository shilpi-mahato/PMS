package com.pms.performance_management_system.appraisal.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.pms.performance_management_system.common.Db.Db;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

class ReleaseReadinessTest {

    @Test
    void reportsMissingMissedAndInvalidStagesForEligibleEmployees() {
        JdbcClient jdbc = JdbcClient.create(new DriverManagerDataSource(
                "jdbc:h2:mem:release-readiness;DB_CLOSE_DELAY=-1", "sa", ""));
        jdbc.sql("""
                CREATE TABLE employee (
                    employee_id BIGINT PRIMARY KEY,
                    employee_code VARCHAR(30) NOT NULL
                )
                """).update();
        jdbc.sql("""
                CREATE TABLE employee_cycle (
                    employee_cycle_id BIGINT PRIMARY KEY,
                    cycle_id BIGINT NOT NULL,
                    employee_id BIGINT NOT NULL,
                    progress_status VARCHAR(30) NOT NULL,
                    final_rating DECIMAL(4, 2),
                    removed_at TIMESTAMP
                )
                """).update();
        jdbc.sql("""
                CREATE TABLE evaluation (
                    evaluation_id BIGINT PRIMARY KEY,
                    employee_cycle_id BIGINT NOT NULL,
                    evaluation_type VARCHAR(20) NOT NULL,
                    status VARCHAR(20) NOT NULL,
                    overall_score DECIMAL(4, 2)
                )
                """).update();

        jdbc.sql("INSERT INTO employee VALUES (1, 'EMP001'), (2, 'EMP002'), (3, 'EMP003'), (4, 'EMP004')")
                .update();
        jdbc.sql("""
                INSERT INTO employee_cycle
                    (employee_cycle_id, cycle_id, employee_id, progress_status, final_rating, removed_at)
                VALUES
                    (101, 5, 1, 'L3_SUBMITTED', 4.25, NULL),
                    (102, 5, 2, 'L2_SUBMITTED', NULL, NULL),
                    (103, 5, 3, 'SELF_SUBMITTED', NULL, NULL),
                    (104, 5, 4, 'L2_SUBMITTED', NULL, CURRENT_TIMESTAMP)
                """).update();
        jdbc.sql("""
                INSERT INTO evaluation
                    (evaluation_id, employee_cycle_id, evaluation_type, status, overall_score)
                VALUES
                    (1, 101, 'SELF', 'SUBMITTED', 4.00),
                    (2, 101, 'L1', 'SUBMITTED', 4.25),
                    (3, 101, 'L2', 'SUBMITTED', 4.50),
                    (4, 101, 'L3', 'SUBMITTED', 4.25),
                    (5, 102, 'SELF', 'SUBMITTED', 4.00),
                    (6, 102, 'L1', 'SUBMITTED', 4.25),
                    (7, 102, 'L2', 'SUBMITTED', 4.50),
                    (8, 102, 'L3', 'DRAFT', NULL),
                    (9, 103, 'SELF', 'SUBMITTED', 4.00),
                    (10, 103, 'L1', 'MISSED', NULL),
                    (11, 103, 'L2', 'DRAFT', NULL)
                """).update();

        Map<Long, List<ReleaseReadiness.IncompleteEmployee>> incomplete =
                new ReleaseReadiness(new Db(jdbc)).incompleteByCycleIds(List.of(5L));

        assertThat(incomplete.get(5L))
                .extracting(ReleaseReadiness.IncompleteEmployee::employeeCode)
                .containsExactly("EMP002", "EMP003");
        assertThat(incomplete.get(5L).get(0).pendingStages())
                .containsExactly("L3 Review (not submitted)", "Final rating (not finalized)");
        assertThat(incomplete.get(5L).get(1).pendingStages())
                .containsExactly("L1 Review (missed)", "L2 Review (not submitted)",
                        "L3 Review (missing)", "Final rating (not finalized)");
    }

    @Test
    void flagsAnEvaluationSubmittedWithoutAValidScore() {
        JdbcClient jdbc = JdbcClient.create(new DriverManagerDataSource(
                "jdbc:h2:mem:release-invalid-score;DB_CLOSE_DELAY=-1", "sa", ""));
        jdbc.sql("CREATE TABLE employee (employee_id BIGINT PRIMARY KEY, employee_code VARCHAR(30))").update();
        jdbc.sql("""
                CREATE TABLE employee_cycle (
                    employee_cycle_id BIGINT PRIMARY KEY, cycle_id BIGINT, employee_id BIGINT,
                    progress_status VARCHAR(30), final_rating DECIMAL(4, 2), removed_at TIMESTAMP
                )
                """).update();
        jdbc.sql("""
                CREATE TABLE evaluation (
                    evaluation_id BIGINT PRIMARY KEY, employee_cycle_id BIGINT,
                    evaluation_type VARCHAR(20), status VARCHAR(20), overall_score DECIMAL(4, 2)
                )
                """).update();
        jdbc.sql("INSERT INTO employee VALUES (1, 'EMP001')").update();
        jdbc.sql("""
                INSERT INTO employee_cycle
                    (employee_cycle_id, cycle_id, employee_id, progress_status, final_rating)
                VALUES (101, 5, 1, 'L3_SUBMITTED', 4.0)
                """).update();
        jdbc.sql("""
                INSERT INTO evaluation
                    (evaluation_id, employee_cycle_id, evaluation_type, status, overall_score)
                VALUES
                    (1, 101, 'SELF', 'SUBMITTED', 4.0),
                    (2, 101, 'L1', 'SUBMITTED', 4.0),
                    (3, 101, 'L2', 'SUBMITTED', 4.0),
                    (4, 101, 'L3', 'SUBMITTED', NULL)
                """).update();

        var incomplete = new ReleaseReadiness(new Db(jdbc)).incompleteByCycleIds(List.of(5L));

        assertThat(incomplete.get(5L).get(0).pendingStages())
                .contains("L3 Review (invalid score)");
    }
}
