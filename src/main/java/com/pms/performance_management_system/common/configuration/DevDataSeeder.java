package com.pms.performance_management_system.common.configuration;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Creates test logins for local development. Runs only with the dev profile. */
@Component
@Profile("dev")
@RequiredArgsConstructor
public class DevDataSeeder implements CommandLineRunner {

    private static final String PASSWORD = "Password@123";

    private final JdbcClient jdbc;
    private final PasswordEncoder encoder;

    @Override
    @Transactional
    public void run(String... args) {
        long humans = jdbc.sql("SELECT COUNT(*) FROM app_user WHERE account_type = 'HUMAN'")
                .query(Long.class).single();
        if (humans > 0) {
            return;
        }

        long satish = create("EMP001", "Satish Kumar", "Gumma", "satish", "HR_MANAGER", null, null);
        grant(satish, "HR_ADMIN");

        // Reviewers: L1 = tech lead, L2 = reporting manager, L3 = the manager's manager
        long director = create("EMP002", "Director", "Placeholder", "director", "DIRECTOR", null, null);
        long rajshekar = create("EMP003", "Rajshekar", "Yarram", "rajshekar",
                "REPORTING_MANAGER", director, null);
        long saiKiran = create("EMP004", "Sai", "Kiran", "saikiran", "TECH_LEAD", rajshekar, null);

        create("EMP005", "Shilpi", "Mahato", "shilpi", "SOFTWARE_ENGINEER", rajshekar, saiKiran);
        create("EMP006", "Sathi", "Ghatuary", "sathi", "SOFTWARE_ENGINEER", rajshekar, saiKiran);
        create("EMP007", "Charan", "Akula", "charan", "SOFTWARE_ENGINEER", rajshekar, saiKiran);
        jdbc.sql("UPDATE employee SET is_appraisal_exempt = TRUE "
                + "WHERE tech_lead_id IS NULL OR manager_id IS NULL").update();
    }

    /** Adds an employee, their login and the EMPLOYEE role. */
    private long create(String code, String firstName, String lastName, String username,
                        String designation, Long managerId, Long techLeadId) {
        jdbc.sql("""
                INSERT INTO employee (employee_code, first_name, last_name, email,
                    department_id, designation_id, manager_id, tech_lead_id, date_of_joining)
                SELECT ?, ?, ?, ?, department_id, designation_id, ?, ?, '2025-01-01'
                FROM designation WHERE designation_code = ?
                """)
                .params(code, firstName, lastName, username + "@example.com", managerId, techLeadId, designation)
                .update();

        long employeeId = jdbc.sql("SELECT employee_id FROM employee WHERE employee_code = ?")
                .param(code).query(Long.class).single();

        jdbc.sql("""
                INSERT INTO app_user (username, password_hash, account_type, employee_id)
                VALUES (?, ?, 'HUMAN', ?)
                """)
                .params(username, encoder.encode(PASSWORD), employeeId)
                .update();

        grant(employeeId, "EMPLOYEE");
        return employeeId;
    }

    private void grant(long employeeId, String roleCode) {
        jdbc.sql("""
                INSERT INTO employee_role_mapping (employee_id, role_id)
                SELECT ?, role_id FROM role_master WHERE role_code = ?
                """)
                .params(employeeId, roleCode)
                .update();
    }

}

