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
    void appliesAllMigrationsAndChecksCurrentKpiAndSecuritySchema()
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
        assertThat(flyway.info().current().getVersion().getVersion()).isEqualTo("25");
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
        try (Connection connection = DriverManager.getConnection(url, username, password);
             PreparedStatement statement = connection.prepareStatement("""
                     SELECT is_nullable
                     FROM information_schema.columns
                     WHERE table_schema = DATABASE()
                       AND table_name = 'kpi_request'
                       AND column_name = 'kpi_id'
                     """);
             ResultSet rows = statement.executeQuery()) {
            assertThat(rows.next()).isTrue();
            assertThat(rows.getString("is_nullable")).isEqualTo("YES");
        }
        try (Connection connection = DriverManager.getConnection(url, username, password);
             PreparedStatement statement = connection.prepareStatement("""
                     SELECT COUNT(*)
                     FROM information_schema.columns
                     WHERE table_schema = DATABASE()
                       AND table_name = 'kpi_request'
                       AND column_name IN (
                           'request_type', 'proposed_name', 'proposed_description',
                           'suggested_category', 'measurement_criteria'
                       )
                     """);
             ResultSet rows = statement.executeQuery()) {
            assertThat(rows.next()).isTrue();
            assertThat(rows.getInt(1)).isEqualTo(5);
        }
        try (Connection connection = DriverManager.getConnection(url, username, password);
             PreparedStatement statement = connection.prepareStatement("""
                     SELECT COUNT(*)
                     FROM role_resource_permission rrp
                     JOIN role_master r ON r.role_id = rrp.role_id
                     JOIN resource_master res ON res.resource_id = rrp.resource_id
                     JOIN permission_master p ON p.permission_id = rrp.permission_id
                     WHERE r.role_code = 'HR_ADMIN'
                       AND res.resource_code = 'KPI_REQUESTS'
                       AND p.permission_code IN ('VIEW', 'APPROVE')
                       AND rrp.is_active = TRUE
                     """);
             ResultSet rows = statement.executeQuery()) {
            assertThat(rows.next()).isTrue();
            assertThat(rows.getInt(1)).isEqualTo(2);
        }
    }
}
