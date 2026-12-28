package com.pms.performance_management_system.common.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;

class AuditHistoryServiceTest {

    private JdbcTemplate jdbc;
    private AuditHistoryService service;

    @BeforeEach
    void setUp() {
        JdbcDataSource dataSource = new JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:audit_" + UUID.randomUUID() + ";MODE=MYSQL;DB_CLOSE_DELAY=-1");
        jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("CREATE TABLE app_user (user_id BIGINT PRIMARY KEY, username VARCHAR(100))");
        jdbc.execute("""
                CREATE TABLE audit_log (
                    audit_log_id BIGINT PRIMARY KEY,
                    entity_type VARCHAR(50),
                    entity_id BIGINT,
                    action VARCHAR(50),
                    performed_by BIGINT,
                    performed_at TIMESTAMP,
                    description VARCHAR(1000)
                )
                """);
        jdbc.update("INSERT INTO app_user VALUES (1, 'hr.admin')");
        jdbc.update("INSERT INTO audit_log VALUES (1, 'CYCLE', 10, 'LAUNCH', 1, ?, 'Cycle launched')",
                Timestamp.valueOf(LocalDateTime.of(2026, 12, 26, 10, 0)));
        jdbc.update("INSERT INTO audit_log VALUES (2, 'EMPLOYEE', 20, 'UPDATE', 1, ?, 'Profile updated')",
                Timestamp.valueOf(LocalDateTime.of(2026, 12, 27, 10, 0)));
        service = new AuditHistoryService(JdbcClient.create(dataSource));
    }

    @Test
    void searchesAndPagesAuditEntries() {
        var page = service.list("hr.admin", null, null, null, null, 0, 1);

        assertThat(page.total()).isEqualTo(2);
        assertThat(page.items()).hasSize(1);
        assertThat(page.items().get(0).actor()).isEqualTo("hr.admin");
        assertThat(page.items().get(0).id()).isEqualTo(2);
    }

    @Test
    void rejectsInvertedDateRange() {
        assertThatThrownBy(() -> service.list("", null, null,
                LocalDate.of(2026, 12, 27), LocalDate.of(2026, 12, 26), 0, 20))
                .isInstanceOf(com.pms.performance_management_system.common.exception_handling.BusinessRuleException.class)
                .hasMessageContaining("start date");
    }
}
