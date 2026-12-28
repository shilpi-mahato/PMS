package com.pms.performance_management_system.employee_management.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.pms.performance_management_system.employee_management.entity.EmploymentStatus;
import java.time.LocalDate;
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
class EmployeeRepositoryTest {

    @Autowired
    private EmployeeRepository employees;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void insertEmployeeGraph() {
        LocalDateTime created = LocalDateTime.of(2026, 1, 1, 0, 0);
        jdbc.update("""
                INSERT INTO department (department_code, department_name, is_active, created_at)
                VALUES (?, ?, ?, ?)
                """, "OPS", "Operations", true, created);
        Long departmentId = jdbc.queryForObject(
                "SELECT department_id FROM department WHERE department_code = ?", Long.class, "OPS");
        jdbc.update("""
                INSERT INTO designation (designation_code, designation_name, department_id,
                    is_active, created_at)
                VALUES (?, ?, ?, ?, ?)
                """, "ANL", "Analyst", departmentId, true, created);
        Long designationId = jdbc.queryForObject(
                "SELECT designation_id FROM designation WHERE designation_code = ?", Long.class, "ANL");
        jdbc.update("""
                INSERT INTO employee (employee_code, first_name, last_name, email, department_id,
                    designation_id, date_of_joining, employment_status, version, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, "EMP_01", "Taylor", "Employee", "Taylor@Example.test", departmentId,
                designationId, LocalDate.of(2024, 1, 15), EmploymentStatus.ACTIVE.name(), 0L, created);
    }

    @Test
    void shouldFindEmployeeByCaseInsensitiveEmailAndCheckUniqueFields() {
        assertThat(employees.findByEmailIgnoreCase("taylor@example.TEST"))
                .isPresent()
                .get()
                .extracting(employee -> employee.getEmployeeCode())
                .isEqualTo("EMP_01");
        assertThat(employees.existsByEmployeeCode("EMP_01")).isTrue();
        assertThat(employees.existsByEmailIgnoreCase("TAYLOR@example.test")).isTrue();
        assertThat(employees.existsByEmailIgnoreCase("missing@example.test")).isFalse();
    }

    @Test
    void shouldSearchWithEscapedWildcardsAndStatusFilter() {
        var matches = employees.search(
                "%emp!_%", EmploymentStatus.ACTIVE, null, null, PageRequest.of(0, 10));
        var inactive = employees.search(
                "%emp!_%", EmploymentStatus.INACTIVE, null, null, PageRequest.of(0, 10));

        assertThat(matches.getTotalElements()).isEqualTo(1);
        assertThat(matches.getContent()).extracting(employee -> employee.getEmployeeCode())
                .containsExactly("EMP_01");
        assertThat(inactive.getTotalElements()).isZero();
    }
}
