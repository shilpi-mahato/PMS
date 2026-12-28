package com.pms.performance_management_system.common.configuration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.pms.performance_management_system.common.Db.Db;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.support.TransactionTemplate;

class ProductionAdminInitializerTest {

    private JdbcClient jdbc;
    private Db db;
    private JdbcDataSource dataSource;
    private TransactionTemplate transactions;
    private BCryptPasswordEncoder passwordEncoder;
    private MockEnvironment environment;
    private ProductionAdminInitializer initializer;

    @BeforeEach
    void setUp() {
        dataSource = new JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:admin_bootstrap_" + UUID.randomUUID() + ";MODE=MYSQL;DB_CLOSE_DELAY=-1");
        jdbc = JdbcClient.create(dataSource);
        db = new Db(jdbc);
        transactions = new TransactionTemplate(new DataSourceTransactionManager(dataSource));
        passwordEncoder = new BCryptPasswordEncoder();
        environment = bootstrapEnvironment();
        createSchemaAndSeedReferenceRows();
        initializer = new ProductionAdminInitializer(db, passwordEncoder, environment);
    }

    @Test
    void shouldCreateFirstAdminWithEncodedPasswordAndRequiredRole() {
        runInitializer();

        assertThat(db.count("""
                SELECT COUNT(*) AS n FROM app_user
                WHERE username = 'pms-admin' AND account_type = 'HUMAN'
                  AND is_enabled = TRUE AND must_change_password = TRUE
                """)).isEqualTo(1);
        String passwordHash = db.find("SELECT password_hash FROM app_user WHERE username = 'pms-admin'")
                .orElseThrow().str("password_hash");
        assertThat(passwordHash).isNotEqualTo("BootstrapPassword!2026");
        assertThat(passwordEncoder.matches("BootstrapPassword!2026", passwordHash)).isTrue();
        assertThat(db.count("""
                SELECT COUNT(*) AS n
                FROM app_user u
                JOIN employee_role_mapping m ON m.employee_id = u.employee_id AND m.is_active = TRUE
                JOIN role_master r ON r.role_id = m.role_id AND r.is_active = TRUE
                WHERE u.username = 'pms-admin' AND r.role_code = 'HR_ADMIN'
                """)).isEqualTo(1);
        assertThat(db.count("""
                SELECT COUNT(*) AS n FROM employee
                WHERE employee_code = 'BOOTSTRAP-HR-001' AND is_appraisal_exempt = TRUE
                """)).isEqualTo(1);
        assertThat(db.count("""
                SELECT COUNT(*) AS n
                FROM employee e
                JOIN department d ON d.department_id = e.department_id
                JOIN designation g ON g.designation_id = e.designation_id
                                      AND g.department_id = e.department_id
                WHERE e.employee_code = 'BOOTSTRAP-HR-001'
                  AND d.department_code = 'HR'
                  AND g.designation_code = 'HR_MANAGER'
                """)).isEqualTo(1);
    }

    @Test
    void shouldNotCreateDuplicateAdminWhenInitializerRunsAgain() {
        runInitializer();
        runInitializer();

        assertThat(db.count("SELECT COUNT(*) AS n FROM app_user WHERE account_type = 'HUMAN'")).isEqualTo(1);
        assertThat(db.count("SELECT COUNT(*) AS n FROM employee WHERE employee_code = 'BOOTSTRAP-HR-001'"))
                .isEqualTo(1);
    }

    @Test
    void shouldSerializeConcurrentInitializationsAcrossInstances() throws Exception {
        ProductionAdminInitializer secondInstance =
                new ProductionAdminInitializer(db, passwordEncoder, environment);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Future<?> first = executor.submit(() -> runTogether(ready, start, initializer));
            Future<?> second = executor.submit(() -> runTogether(ready, start, secondInstance));

            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            first.get(10, TimeUnit.SECONDS);
            second.get(10, TimeUnit.SECONDS);

            assertThat(db.count("SELECT COUNT(*) AS n FROM app_user WHERE account_type = 'HUMAN'")).isEqualTo(1);
            assertThat(db.count("SELECT COUNT(*) AS n FROM employee")).isEqualTo(1);
        } finally {
            start.countDown();
            executor.shutdownNow();
            assertThat(executor.awaitTermination(5, TimeUnit.SECONDS)).isTrue();
        }
    }

    @Test
    void shouldRollBackEmployeeAndAccountWhenRoleAssignmentFails() {
        jdbc.sql("""
                ALTER TABLE employee_role_mapping
                ADD CONSTRAINT chk_test_role_assignment_failure CHECK (role_id <> 1)
                """).update();

        assertThatThrownBy(this::runInitializer)
                .isInstanceOf(DataIntegrityViolationException.class);

        assertThat(db.count("SELECT COUNT(*) AS n FROM employee")).isZero();
        assertThat(db.count("SELECT COUNT(*) AS n FROM app_user WHERE account_type = 'HUMAN'")).isZero();
    }

    @Test
    void shouldNotOverwriteExistingEnabledAdmin() {
        long employeeId = insertEmployee("EXISTING-HR-001", "Existing", "Admin", "existing@example.test");
        db.update("""
                INSERT INTO app_user (
                    username, password_hash, account_type, employee_id, is_enabled, must_change_password
                ) VALUES ('existing-admin', 'existing-hash', 'HUMAN', ?, TRUE, FALSE)
                """, employeeId);
        db.update("""
                INSERT INTO employee_role_mapping (employee_id, role_id, is_active)
                VALUES (?, 1, TRUE)
                """, employeeId);
        environment = new MockEnvironment();
        initializer = new ProductionAdminInitializer(db, passwordEncoder, environment);

        runInitializer();

        assertThat(db.find("SELECT password_hash FROM app_user WHERE username = 'existing-admin'")
                .orElseThrow().str("password_hash")).isEqualTo("existing-hash");
        assertThat(db.count("SELECT COUNT(*) AS n FROM app_user WHERE account_type = 'HUMAN'")).isEqualTo(1);
    }

    @Test
    void shouldFailClearlyWhenBootstrapConfigurationIsMissing() {
        environment = new MockEnvironment();
        initializer = new ProductionAdminInitializer(db, passwordEncoder, environment);

        assertThatThrownBy(this::runInitializer)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("PMS_BOOTSTRAP_ADMIN_USERNAME");

        assertThat(db.count("SELECT COUNT(*) AS n FROM app_user WHERE account_type = 'HUMAN'")).isZero();
        assertThat(db.count("SELECT COUNT(*) AS n FROM employee")).isZero();
    }

    @Test
    void shouldRejectBlankBootstrapUsername() {
        environment = bootstrapEnvironment().withProperty("PMS_BOOTSTRAP_ADMIN_USERNAME", "   ");
        initializer = new ProductionAdminInitializer(db, passwordEncoder, environment);

        assertThatThrownBy(this::runInitializer)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("PMS_BOOTSTRAP_ADMIN_USERNAME");

        assertThat(db.count("SELECT COUNT(*) AS n FROM app_user WHERE account_type = 'HUMAN'")).isZero();
        assertThat(db.count("SELECT COUNT(*) AS n FROM employee")).isZero();
    }

    @Test
    void shouldRejectBootstrapUsernameLongerThanColumnLimit() {
        environment = bootstrapEnvironment().withProperty(
                "PMS_BOOTSTRAP_ADMIN_USERNAME", "u".repeat(101));
        initializer = new ProductionAdminInitializer(db, passwordEncoder, environment);

        assertThatThrownBy(this::runInitializer)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("PMS_BOOTSTRAP_ADMIN_USERNAME must be non-blank and no longer than 100");

        assertThat(db.count("SELECT COUNT(*) AS n FROM app_user WHERE account_type = 'HUMAN'")).isZero();
        assertThat(db.count("SELECT COUNT(*) AS n FROM employee")).isZero();
    }

    @Test
    void shouldNotRegisterDevelopmentSeederWithProductionProfile() {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.getEnvironment().setActiveProfiles("prod");
            context.register(DevDataSeeder.class);
            context.refresh();

            assertThat(context.getBeansOfType(DevDataSeeder.class)).isEmpty();
        }
    }

    @Test
    void shouldNotRegisterProductionInitializerOutsideProductionProfile() {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.getEnvironment().setActiveProfiles("dev");
            context.register(ProductionAdminInitializer.class);
            context.refresh();

            assertThat(context.getBeansOfType(ProductionAdminInitializer.class)).isEmpty();
        }
    }

    @Test
    void shouldRejectDuplicateBootstrapUsernameWithoutChangingExistingAccount() {
        long employeeId = insertEmployee("EXISTING-EMP-001", "Existing", "Person", "existing@example.test");
        db.update("""
                INSERT INTO app_user (
                    username, password_hash, account_type, employee_id, is_enabled, must_change_password
                ) VALUES ('pms-admin', 'existing-hash', 'HUMAN', ?, TRUE, FALSE)
                """, employeeId);

        assertThatThrownBy(this::runInitializer)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("bootstrap username is already in use");

        assertThat(db.find("SELECT password_hash FROM app_user WHERE username = 'pms-admin'")
                .orElseThrow().str("password_hash")).isEqualTo("existing-hash");
        assertThat(db.count("SELECT COUNT(*) AS n FROM employee")).isEqualTo(1);
    }

    @Test
    void shouldRejectDuplicateBootstrapEmployeeCodeWithoutCreatingAccount() {
        insertEmployee("BOOTSTRAP-HR-001", "Existing", "Person", "existing@example.test");

        assertThatThrownBy(this::runInitializer)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("bootstrap employee code is already in use");

        assertThat(db.count("SELECT COUNT(*) AS n FROM app_user WHERE account_type = 'HUMAN'")).isZero();
        assertThat(db.count("SELECT COUNT(*) AS n FROM employee")).isEqualTo(1);
    }

    @Test
    void shouldRejectDuplicateBootstrapEmailWithoutCreatingAccount() {
        insertEmployee("EXISTING-EMP-001", "Existing", "Person", "pms-admin@example.test");

        assertThatThrownBy(this::runInitializer)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("bootstrap employee email is already in use");

        assertThat(db.count("SELECT COUNT(*) AS n FROM app_user WHERE account_type = 'HUMAN'")).isZero();
        assertThat(db.count("SELECT COUNT(*) AS n FROM employee")).isEqualTo(1);
    }

    @Test
    void shouldRejectInvalidBootstrapEmailBeforeCreatingRecords() {
        environment = bootstrapEnvironment().withProperty("PMS_BOOTSTRAP_ADMIN_EMAIL", "not-an-email");
        initializer = new ProductionAdminInitializer(db, passwordEncoder, environment);

        assertThatThrownBy(this::runInitializer)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("PMS_BOOTSTRAP_ADMIN_EMAIL must be a valid email address");

        assertThat(db.count("SELECT COUNT(*) AS n FROM app_user WHERE account_type = 'HUMAN'")).isZero();
        assertThat(db.count("SELECT COUNT(*) AS n FROM employee")).isZero();
    }

    @Test
    void shouldRejectBootstrapPasswordOver72Utf8BytesBeforeCreatingRecords() {
        environment = bootstrapEnvironment()
                .withProperty("PMS_BOOTSTRAP_ADMIN_PASSWORD", "\uD83D\uDE00".repeat(19));
        initializer = new ProductionAdminInitializer(db, passwordEncoder, environment);

        assertThatThrownBy(this::runInitializer)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("PMS_BOOTSTRAP_ADMIN_PASSWORD")
                .hasMessageContaining("72 UTF-8 bytes");

        assertThat(db.count("SELECT COUNT(*) AS n FROM app_user WHERE account_type = 'HUMAN'")).isZero();
        assertThat(db.count("SELECT COUNT(*) AS n FROM employee")).isZero();
    }

    private void runInitializer() {
        runInitializer(initializer);
    }

    private void runInitializer(ProductionAdminInitializer target) {
        transactions.executeWithoutResult(status -> target.run(null));
    }

    private void runTogether(CountDownLatch ready, CountDownLatch start,
                             ProductionAdminInitializer target) {
        ready.countDown();
        try {
            if (!start.await(5, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Concurrent bootstrap test did not start");
            }
            runInitializer(target);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Concurrent bootstrap test was interrupted", ex);
        }
    }

    private long insertEmployee(String code, String firstName, String lastName, String email) {
        return db.insert("""
                INSERT INTO employee (
                    employee_code, first_name, last_name, email, department_id, designation_id,
                    date_of_joining, employment_status, is_appraisal_exempt
                )
                VALUES (?, ?, ?, ?, 1, 1, CURRENT_DATE, 'ACTIVE', FALSE)
                """, code, firstName, lastName, email);
    }

    private void createSchemaAndSeedReferenceRows() {
        jdbc.sql("""
                CREATE TABLE app_user (
                    user_id BIGINT AUTO_INCREMENT PRIMARY KEY,
                    username VARCHAR(100) NOT NULL UNIQUE,
                    password_hash VARCHAR(255) NOT NULL,
                    account_type VARCHAR(20) NOT NULL,
                    employee_id BIGINT UNIQUE,
                    is_enabled BOOLEAN NOT NULL,
                    must_change_password BOOLEAN NOT NULL DEFAULT FALSE,
                    created_by BIGINT
                )
                """).update();
        jdbc.sql("""
                CREATE TABLE department (
                    department_id BIGINT PRIMARY KEY,
                    department_code VARCHAR(30) NOT NULL UNIQUE,
                    is_active BOOLEAN NOT NULL
                )
                """).update();
        jdbc.sql("""
                CREATE TABLE designation (
                    designation_id BIGINT PRIMARY KEY,
                    designation_code VARCHAR(50) NOT NULL UNIQUE,
                    department_id BIGINT NOT NULL,
                    is_active BOOLEAN NOT NULL
                )
                """).update();
        jdbc.sql("""
                CREATE TABLE employee (
                    employee_id BIGINT AUTO_INCREMENT PRIMARY KEY,
                    employee_code VARCHAR(30) NOT NULL UNIQUE,
                    first_name VARCHAR(100) NOT NULL,
                    last_name VARCHAR(100) NOT NULL,
                    email VARCHAR(255) NOT NULL UNIQUE,
                    department_id BIGINT NOT NULL,
                    designation_id BIGINT NOT NULL,
                    date_of_joining DATE NOT NULL,
                    employment_status VARCHAR(20) NOT NULL,
                    is_appraisal_exempt BOOLEAN NOT NULL,
                    created_by BIGINT
                )
                """).update();
        jdbc.sql("""
                CREATE TABLE role_master (
                    role_id BIGINT PRIMARY KEY,
                    role_code VARCHAR(30) NOT NULL UNIQUE,
                    is_active BOOLEAN NOT NULL
                )
                """).update();
        jdbc.sql("""
                CREATE TABLE employee_role_mapping (
                    employee_role_id BIGINT AUTO_INCREMENT PRIMARY KEY,
                    employee_id BIGINT NOT NULL,
                    role_id BIGINT NOT NULL,
                    is_active BOOLEAN NOT NULL,
                    created_by BIGINT,
                    UNIQUE (employee_id, role_id)
                )
                """).update();

        jdbc.sql("INSERT INTO department VALUES (1, 'HR', TRUE)").update();
        jdbc.sql("INSERT INTO designation VALUES (1, 'HR_MANAGER', 1, TRUE)").update();
        jdbc.sql("INSERT INTO role_master VALUES (1, 'HR_ADMIN', TRUE)").update();
    }

    private static MockEnvironment bootstrapEnvironment() {
        return new MockEnvironment()
                .withProperty("PMS_BOOTSTRAP_ADMIN_USERNAME", "pms-admin")
                .withProperty("PMS_BOOTSTRAP_ADMIN_PASSWORD", "BootstrapPassword!2026")
                .withProperty("PMS_BOOTSTRAP_ADMIN_EMPLOYEE_CODE", "BOOTSTRAP-HR-001")
                .withProperty("PMS_BOOTSTRAP_ADMIN_FIRST_NAME", "PMS")
                .withProperty("PMS_BOOTSTRAP_ADMIN_LAST_NAME", "Administrator")
                .withProperty("PMS_BOOTSTRAP_ADMIN_EMAIL", "pms-admin@example.test");
    }
}
