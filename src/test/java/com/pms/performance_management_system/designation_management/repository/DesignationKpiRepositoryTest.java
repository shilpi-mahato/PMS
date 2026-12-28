package com.pms.performance_management_system.designation_management.repository;

import static org.assertj.core.api.Assertions.assertThat;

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
class DesignationKpiRepositoryTest {

    @Autowired
    private DesignationKpiRepository designationKpis;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void insertKpiMappings() {
        LocalDateTime created = LocalDateTime.of(2026, 1, 1, 0, 0);
        insert(31L, 11L, "Complete quarterly analysis", created);
        insert(31L, 12L, "Deliver planned work", created);
        insert(32L, 13L, "Support the team", created);
    }

    @Test
    void shouldFindKpiMappingsForRequestedCategoryMappingsOnly() {
        var mappings = designationKpis.findAllByDesignationCategoryIdIn(java.util.List.of(31L));

        assertThat(mappings).hasSize(2)
                .extracting(mapping -> mapping.getKpiId())
                .containsExactlyInAnyOrder(11L, 12L);
        assertThat(designationKpis.findAllByDesignationCategoryIdIn(java.util.List.of(99L))).isEmpty();
    }

    private void insert(long designationCategoryId, long kpiId, String target, LocalDateTime created) {
        jdbc.update("""
                INSERT INTO designation_kpi (designation_category_id, category_id, kpi_id,
                    target_description, is_active, created_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """, designationCategoryId, 4L, kpiId, target, true, created);
    }
}
