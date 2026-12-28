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
class DesignationRepositoryTest {

    @Autowired
    private DesignationRepository designations;

    @Autowired
    private JdbcTemplate jdbc;

    private Long departmentId;

    @BeforeEach
    void insertDesignations() {
        LocalDateTime created = LocalDateTime.of(2026, 1, 1, 0, 0);
        jdbc.update("""
                INSERT INTO department (department_code, department_name, is_active, created_at)
                VALUES (?, ?, ?, ?)
                """, "OPS", "Operations", true, created);
        departmentId = jdbc.queryForObject(
                "SELECT department_id FROM department WHERE department_code = ?", Long.class, "OPS");
        insert("SEN", "Senior Analyst", true, created);
        insert("JUN", "Junior Analyst", true, created);
        insert("OLD", "Legacy Analyst", false, created);
    }

    @Test
    void shouldReturnActiveDesignationsInNameOrderAndResolveDepartment() {
        var active = designations.findByDepartment_IdAndActiveTrueOrderByName(departmentId);

        assertThat(active).extracting(item -> item.getName())
                .containsExactly("Junior Analyst", "Senior Analyst");
        assertThat(designations.findDepartmentIdById(id("SEN"))).contains(departmentId);
        assertThat(designations.findDepartmentIdById(-1L)).isEmpty();
    }

    private void insert(String code, String name, boolean active, LocalDateTime created) {
        jdbc.update("""
                INSERT INTO designation (designation_code, designation_name, department_id,
                    is_active, created_at)
                VALUES (?, ?, ?, ?, ?)
                """, code, name, departmentId, active, created);
    }

    private Long id(String code) {
        return jdbc.queryForObject(
                "SELECT designation_id FROM designation WHERE designation_code = ?", Long.class, code);
    }
}
