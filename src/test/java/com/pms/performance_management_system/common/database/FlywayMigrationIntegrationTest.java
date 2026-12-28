package com.pms.performance_management_system.common.database;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Locale;
import java.util.regex.Pattern;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;

class FlywayMigrationIntegrationTest {

    private static final Pattern DEDICATED_TEST_DATABASE =
            Pattern.compile("jdbc:mysql://[^/]+/pms_migration_test(?:\\?.*)?");

    @Test
    void appliesAllMigrationsAndChecksL3IndexLoginAttemptTableAndAdditionalKpiWeightConstraint()
            throws SQLException {
        String url = System.getenv("PMS_MIGRATION_TEST_URL");
        assumeTrue(url != null && !url.isBlank(),
                "Set PMS_MIGRATION_TEST_URL to an empty dedicated MySQL test database to run migration coverage");
        assertThat(url).matches(DEDICATED_TEST_DATABASE);

        String username = System.getenv("PMS_MIGRATION_TEST_USERNAME");
        String password = System.getenv("PMS_MIGRATION_TEST_PASSWORD");
        assertThat(username).isNotBlank();
        assertThat(password).isNotNull();

        Flyway flyway = Flyway.configure()
                .dataSource(url, username, password)
                .load();

        flyway.migrate();

        assertThat(flyway.info().current()).isNotNull();
        assertThat(flyway.info().current().getVersion().getVersion()).isEqualTo("23");
        try (Connection connection = DriverManager.getConnection(url, username, password);
             PreparedStatement statement = connection.prepareStatement("""
                     SELECT COUNT(*)
                     FROM information_schema.statistics
                     WHERE table_schema = DATABASE()
                       AND table_name = 'employee_cycle'
                       AND index_name = 'idx_employee_cycle_l3'
                     """);
             ResultSet rows = statement.executeQuery()) {
            assertThat(rows.next()).isTrue();
            assertThat(rows.getInt(1)).isEqualTo(1);
        }
        try (Connection connection = DriverManager.getConnection(url, username, password);
             PreparedStatement statement = connection.prepareStatement("""
                     SELECT COUNT(*)
                     FROM information_schema.tables
                     WHERE table_schema = DATABASE()
                       AND table_name = 'login_attempt'
                     """);
             ResultSet rows = statement.executeQuery()) {
            assertThat(rows.next()).isTrue();
            assertThat(rows.getInt(1)).isEqualTo(1);
        }
        try (Connection connection = DriverManager.getConnection(url, username, password);
             PreparedStatement statement = connection.prepareStatement("""
                     SELECT check_clause
                     FROM information_schema.check_constraints
                     WHERE constraint_schema = DATABASE()
                       AND constraint_name = 'chk_employee_cycle_kpi_weightage'
                     """);
             ResultSet rows = statement.executeQuery()) {
            assertThat(rows.next()).isTrue();
            String checkClause = rows.getString(1).toUpperCase(Locale.ROOT);
            assertThat(checkClause).contains("ADDITIONAL", "STANDARD", "CATEGORY_WEIGHTAGE_SNAPSHOT");
        }
    }
}
