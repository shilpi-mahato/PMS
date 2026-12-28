package com.pms.performance_management_system.designation_management.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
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
class DesignationCategoryRepositoryTest {

    @Autowired
    private DesignationCategoryRepository designationCategories;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void insertMappings() {
        LocalDateTime created = LocalDateTime.of(2026, 1, 1, 0, 0);
        insert(7L, 11L, new BigDecimal("60.00"), created);
        insert(7L, 12L, new BigDecimal("40.00"), created);
        insert(8L, 13L, new BigDecimal("100.00"), created);
    }

    @Test
    void shouldFindCategoryMappingsForOneDesignation() {
        var mappings = designationCategories.findAllByDesignationId(7L);

        assertThat(mappings).hasSize(2)
                .extracting(mapping -> mapping.getCategoryId())
                .containsExactlyInAnyOrder(11L, 12L);
        assertThat(designationCategories.findAllByDesignationId(99L)).isEmpty();
    }

    private void insert(long designationId, long categoryId, BigDecimal weightage, LocalDateTime created) {
        jdbc.update("""
                INSERT INTO designation_category (designation_id, department_id, category_id,
                    weightage, is_active, created_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """, designationId, 4L, categoryId, weightage, true, created);
    }
}
