package com.pms.performance_management_system.department_management.repository;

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
class DepartmentRepositoryTest {

    @Autowired
    private DepartmentRepository departments;

    @Autowired
    private JdbcTemplate jdbc;

    private Long departmentId;

    @BeforeEach
    void insertDepartment() {
        jdbc.update("""
                INSERT INTO department (department_code, department_name, is_active, created_at)
                VALUES (?, ?, ?, ?)
                """, "FIN", "Finance", true, LocalDateTime.of(2026, 1, 1, 0, 0));
        departmentId = jdbc.queryForObject(
                "SELECT department_id FROM department WHERE department_code = ?", Long.class, "FIN");
    }

    @Test
    void shouldFindDepartmentForSharedAndExclusiveAccess() {
        assertThat(departments.findByIdForShare(departmentId))
                .isPresent()
                .get()
                .extracting(department -> department.getName())
                .isEqualTo("Finance");
        assertThat(departments.findByIdForUpdate(departmentId))
                .isPresent()
                .get()
                .extracting(department -> department.getCode())
                .isEqualTo("FIN");
        assertThat(departments.findByIdForUpdate(-1L)).isEmpty();
    }
}
