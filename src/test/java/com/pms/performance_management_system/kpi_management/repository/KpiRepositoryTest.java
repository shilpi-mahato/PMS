package com.pms.performance_management_system.kpi_management.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase.Replace;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;

@DataJpaTest(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureTestDatabase(replace = Replace.ANY)
class KpiRepositoryTest {

    @Autowired
    private KpiRepository kpis;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void insertKpis() {
        LocalDateTime created = LocalDateTime.of(2026, 1, 1, 0, 0);
        insert(9L, "Quality review", "KPI-1", true, created);
        insert(9L, "Legacy quality", "KPI-2", false, created);
        insert(10L, "Quality review", "KPI-3", true, created);
    }

    @Test
    void shouldFilterKpisByCategoryTextAndActivity() {
        var active = kpis.search(9L, "%quality%", true, PageRequest.of(0, 10));
        var inactive = kpis.search(9L, "%", false, PageRequest.of(0, 10));

        assertThat(active.getContent()).extracting(kpi -> kpi.getName())
                .containsExactly("Quality review");
        assertThat(inactive.getContent()).extracting(kpi -> kpi.getName())
                .containsExactly("Legacy quality");
        assertThat(kpis.existsByCategoryIdAndNameIgnoreCase(9L, "QUALITY REVIEW")).isTrue();
        assertThat(kpis.existsByCategoryIdAndNameIgnoreCaseAndIdNot(9L, "Quality review", 1L)).isFalse();
    }

    private void insert(long categoryId, String name, String code, boolean active, LocalDateTime created) {
        jdbc.update("""
                INSERT INTO kpi (category_id, kpi_name, kpi_code, description, is_active, version, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, categoryId, name, code, "Description", active, 0L, created);
    }
}
