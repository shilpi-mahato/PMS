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
class KpiCategoryRepositoryTest {

    @Autowired
    private KpiCategoryRepository categories;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void insertCategories() {
        LocalDateTime created = LocalDateTime.of(2026, 1, 1, 0, 0);
        insert(7L, "Quality", "CAT-1", true, created);
        insert(7L, "Legacy", "CAT-2", false, created);
        insert(8L, "Quality", "CAT-3", true, created);
    }

    @Test
    void shouldSearchCategoriesByDepartmentTextAndActivity() {
        var active = categories.search(7L, "%quality%", true, PageRequest.of(0, 10));
        var inactive = categories.search(7L, "%", false, PageRequest.of(0, 10));

        assertThat(active.getContent()).extracting(category -> category.getName())
                .containsExactly("Quality");
        assertThat(inactive.getContent()).extracting(category -> category.getName())
                .containsExactly("Legacy");
        assertThat(categories.existsByDepartmentIdAndNameIgnoreCase(7L, "QUALITY")).isTrue();
        assertThat(categories.existsByDepartmentIdAndNameIgnoreCaseAndIdNot(7L, "Quality", 1L)).isFalse();
    }

    private void insert(long departmentId, String name, String code, boolean active, LocalDateTime created) {
        jdbc.update("""
                INSERT INTO kpi_category (department_id, category_name, category_code, description,
                    is_active, version, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, departmentId, name, code, "Description", active, 0L, created);
    }
}
