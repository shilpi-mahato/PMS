package com.pms.performance_management_system.common.configuration;

import com.pms.performance_management_system.common.Db.Db;
import com.pms.performance_management_system.common.Db.Row;
import java.nio.charset.StandardCharsets;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** Creates the first production HR administrator only when one does not already exist. */
@Component
@Profile("prod")
@RequiredArgsConstructor
@Slf4j
public class ProductionAdminInitializer implements ApplicationRunner {

    private static final String ADMIN_ROLE = "HR_ADMIN";
    private static final String BOOTSTRAP_USERNAME = "PMS_BOOTSTRAP_ADMIN_USERNAME";
    private static final String BOOTSTRAP_PASSWORD = "PMS_BOOTSTRAP_ADMIN_PASSWORD";
    private static final String EMPLOYEE_CODE = "PMS_BOOTSTRAP_ADMIN_EMPLOYEE_CODE";
    private static final String FIRST_NAME = "PMS_BOOTSTRAP_ADMIN_FIRST_NAME";
    private static final String LAST_NAME = "PMS_BOOTSTRAP_ADMIN_LAST_NAME";
    private static final String EMAIL = "PMS_BOOTSTRAP_ADMIN_EMAIL";
    private static final int MIN_PASSWORD_LENGTH = 12;
    private static final int MAX_BCRYPT_BYTES = 72;

    private final Db db;
    private final PasswordEncoder passwordEncoder;
    private final Environment environment;

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void run(ApplicationArguments args) {
        if (hasEnabledHrAdmin()) {
            return;
        }

        BootstrapSettings settings = settings();
        Row adminRole = db.find("""
                SELECT role_id
                FROM role_master
                WHERE role_code = ? AND is_active = TRUE
                FOR UPDATE
                """, ADMIN_ROLE)
                .orElseThrow(() -> new IllegalStateException(
                        "Production admin bootstrap requires the active HR_ADMIN role from the RBAC migrations"));

        if (hasEnabledHrAdmin()) {
            return;
        }

        ensureValuesAvailable(settings);

        Row hrDesignation = db.find("""
                SELECT d.department_id, g.designation_id
                FROM department d
                JOIN designation g ON g.department_id = d.department_id
                WHERE d.department_code = 'HR'
                  AND g.designation_code = 'HR_MANAGER'
                  AND d.is_active = TRUE
                  AND g.is_active = TRUE
                """).orElseThrow(() -> new IllegalStateException(
                "Production admin bootstrap requires the active HR department and HR_MANAGER designation seed data"));

        long employeeId = db.insert("""
                INSERT INTO employee (
                    employee_code, first_name, last_name, email, department_id, designation_id,
                    date_of_joining, employment_status, is_appraisal_exempt
                )
                VALUES (?, ?, ?, ?, ?, ?, CURRENT_DATE, 'ACTIVE', TRUE)
                """, settings.employeeCode(), settings.firstName(), settings.lastName(), settings.email(),
                hrDesignation.num("department_id"), hrDesignation.num("designation_id"));

        db.update("""
                INSERT INTO app_user (
                    username, password_hash, account_type, employee_id, is_enabled,
                    must_change_password
                )
                VALUES (?, ?, 'HUMAN', ?, TRUE, TRUE)
                """, settings.username(), passwordEncoder.encode(settings.password()), employeeId);

        db.update("""
                INSERT INTO employee_role_mapping (employee_id, role_id, is_active)
                VALUES (?, ?, TRUE)
                """, employeeId, adminRole.num("role_id"));

        log.info("Initialized the first production HR administrator; a password change is required at first login.");
    }

    private boolean hasEnabledHrAdmin() {
        return db.count("""
                SELECT COUNT(DISTINCT u.user_id) AS n
                FROM app_user u
                JOIN employee e ON e.employee_id = u.employee_id
                JOIN employee_role_mapping m ON m.employee_id = e.employee_id AND m.is_active = TRUE
                JOIN role_master r ON r.role_id = m.role_id AND r.is_active = TRUE
                WHERE u.account_type = 'HUMAN'
                  AND u.is_enabled = TRUE
                  AND e.employment_status = 'ACTIVE'
                  AND r.role_code = ?
                """, ADMIN_ROLE) > 0;
    }

    private BootstrapSettings settings() {
        String username = required(BOOTSTRAP_USERNAME).strip();
        String password = required(BOOTSTRAP_PASSWORD);
        String employeeCode = required(EMPLOYEE_CODE).strip();
        String firstName = required(FIRST_NAME).strip();
        String lastName = required(LAST_NAME).strip();
        String email = required(EMAIL).strip();

        requireLength(username, BOOTSTRAP_USERNAME, 100);
        requireLength(employeeCode, EMPLOYEE_CODE, 30);
        requireLength(firstName, FIRST_NAME, 100);
        requireLength(lastName, LAST_NAME, 100);
        requireLength(email, EMAIL, 255);
        if (password.length() < MIN_PASSWORD_LENGTH
                || password.getBytes(StandardCharsets.UTF_8).length > MAX_BCRYPT_BYTES) {
            throw new IllegalStateException(
                    BOOTSTRAP_PASSWORD + " must be at least 12 characters and no more than 72 UTF-8 bytes");
        }
        if (!email.matches("[^\\s@]+@[^\\s@]+")) {
            throw new IllegalStateException(EMAIL + " must be a valid email address");
        }
        return new BootstrapSettings(username, password, employeeCode, firstName, lastName, email);
    }

    private String required(String key) {
        String value = environment.getProperty(key);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(
                    "Missing required environment variable " + key
                            + " for first production admin initialization");
        }
        return value;
    }

    private static void requireLength(String value, String key, int maxLength) {
        if (value.isBlank() || value.length() > maxLength) {
            throw new IllegalStateException(key + " must be non-blank and no longer than " + maxLength + " characters");
        }
    }

    private void ensureValuesAvailable(BootstrapSettings settings) {
        if (db.count("SELECT COUNT(*) AS n FROM app_user WHERE username = ?", settings.username()) > 0) {
            throw new IllegalStateException(
                    "The configured bootstrap username is already in use; no existing account was changed");
        }
        if (db.count("SELECT COUNT(*) AS n FROM employee WHERE employee_code = ?", settings.employeeCode()) > 0) {
            throw new IllegalStateException(
                    "The configured bootstrap employee code is already in use; no existing employee was changed");
        }
        if (db.count("SELECT COUNT(*) AS n FROM employee WHERE email = ?", settings.email()) > 0) {
            throw new IllegalStateException(
                    "The configured bootstrap employee email is already in use; no existing employee was changed");
        }
    }

    private record BootstrapSettings(
            String username,
            String password,
            String employeeCode,
            String firstName,
            String lastName,
            String email
    ) {
    }
}
