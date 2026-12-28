package com.pms.performance_management_system.performance_cycle_management.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase.Replace;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.jdbc.core.JdbcTemplate;

@DataJpaTest(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureTestDatabase(replace = Replace.ANY)
class PerformanceCycleRepositoryTest {

    @Autowired
    private PerformanceCycleRepository cycles;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void insertCycle() {
        jdbc.update("""
                INSERT INTO performance_cycle (cycle_code, cycle_name, description, status,
                    review_period_start, review_period_end, goal_setting_end, self_review_end,
                    l1_review_end, l2_review_end, l3_review_end, version, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, "CY-1", "Annual 2026", "Test cycle", "DRAFT",
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31), LocalDate.of(2026, 1, 10),
                LocalDate.of(2026, 1, 20), LocalDate.of(2026, 2, 1), LocalDate.of(2026, 2, 10),
                LocalDate.of(2026, 2, 20), 0L, LocalDateTime.of(2026, 1, 1, 0, 0));
    }

    @Test
    void shouldCountInclusiveOverlapsAndExcludeTheCurrentCycleWhenRequested() {
        assertThat(cycles.countOverlapping(
                LocalDate.of(2026, 12, 31), LocalDate.of(2027, 6, 30), null)).isEqualTo(1);
        assertThat(cycles.countOverlapping(
                LocalDate.of(2026, 12, 31), LocalDate.of(2027, 6, 30), 1L)).isZero();
        assertThat(cycles.countOverlapping(
                LocalDate.of(2027, 1, 1), LocalDate.of(2027, 6, 30), null)).isZero();
    }
}
