package com.pms.performance_management_system.user_management.repository;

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
class AppUserRepositoryTest {

    @Autowired
    private AppUserRepository users;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void insertAccount() {
        jdbc.update("""
                INSERT INTO app_user (username, password_hash, account_type, employee_id, is_enabled,
                    must_change_password, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, "new.employee", "{bcrypt}hash", "HUMAN", null, true, true,
                LocalDateTime.of(2026, 1, 1, 0, 0));
    }

    @Test
    void shouldLookupUsernameAndInitialPasswordRequirement() {
        assertThat(users.findByUsername("new.employee"))
                .isPresent()
                .get()
                .extracting(user -> user.isMustChangePassword())
                .isEqualTo(true);
        assertThat(users.mustChangePasswordByUsername("new.employee")).isTrue();
        assertThat(users.mustChangePasswordByUsername("missing.user")).isNull();
    }
}
