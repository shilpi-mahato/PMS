package com.pms.performance_management_system.user_management.service;

import com.pms.performance_management_system.common.Db.Db;
import com.pms.performance_management_system.common.Db.Row;
import com.pms.performance_management_system.common.audit.AuditLog;
import com.pms.performance_management_system.common.exception_handling.BusinessRuleException;
import com.pms.performance_management_system.common.exception_handling.ConflictException;
import com.pms.performance_management_system.common.exception_handling.ResourceNotFoundException;
import com.pms.performance_management_system.common.security.CurrentUser;
import com.pms.performance_management_system.common.utiity.Paging;
import com.pms.performance_management_system.kpi_management.dto.PageResponse;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(isolation = Isolation.READ_COMMITTED)
public class UserAdministrationService {

    public record RoleOption(String code, String name) {
    }

    public record Account(long id, String username, long employeeId, String employeeCode, String employeeName,
                          boolean enabled, boolean mustChangePassword, List<String> roles) {
    }

    public record CreatedAccount(Account account, String temporaryPassword) {
    }

    public record PasswordReset(String temporaryPassword) {
    }

    private static final String PASSWORD_CHARS =
            "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789!@#$%";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final Db db;
    private final PasswordEncoder passwords;
    private final CurrentUser currentUser;
    private final AuditLog audit;

    @Transactional(readOnly = true)
    public List<RoleOption> roles() {
        return db.list("""
                SELECT role_code, role_name FROM role_master
                WHERE is_active = TRUE ORDER BY role_name""")
                .stream().map(row -> new RoleOption(row.str("role_code"), row.str("role_name"))).toList();
    }

    @Transactional(readOnly = true)
    public PageResponse<Account> list(String query, int page, int size) {
        return list(query, null, page, size);
    }

    @Transactional(readOnly = true)
    public PageResponse<Account> list(String query, Boolean enabled, int page, int size) {
        String like = likePattern(query);
        String from = """
                FROM app_user u
                JOIN employee e ON e.employee_id = u.employee_id
                LEFT JOIN employee_role_mapping m ON m.employee_id = e.employee_id AND m.is_active = TRUE
                LEFT JOIN role_master r ON r.role_id = m.role_id AND r.is_active = TRUE
                WHERE u.account_type = 'HUMAN'
                  AND (? IS NULL OR u.is_enabled = ?)
                  AND (e.employee_code LIKE ? ESCAPE '!' OR e.first_name LIKE ? ESCAPE '!'
                       OR e.last_name LIKE ? ESCAPE '!' OR u.username LIKE ? ESCAPE '!')
                """;
        long total = db.count("SELECT COUNT(DISTINCT u.user_id) AS n " + from,
                enabled, enabled, like, like, like, like);
        List<Account> items = db.list("""
                SELECT u.user_id, u.username, u.employee_id, u.is_enabled, u.must_change_password,
                       e.employee_code, CONCAT(e.first_name, ' ', e.last_name) AS employee_name,
                       GROUP_CONCAT(r.role_code ORDER BY r.role_code SEPARATOR ',') AS role_codes
                """ + from + """
                GROUP BY u.user_id, u.username, u.employee_id, u.is_enabled, u.must_change_password,
                         e.employee_code, e.first_name, e.last_name
                ORDER BY e.employee_code LIMIT ? OFFSET ?""",
                        enabled, enabled, like, like, like, like,
                        Math.min(Math.max(size, 1), Paging.MAX_SIZE),
                        (long) Math.max(page, 0) * Math.min(Math.max(size, 1), Paging.MAX_SIZE))
                .stream().map(UserAdministrationService::account).toList();
        return new PageResponse<>(items, Math.max(page, 0), Math.min(Math.max(size, 1), Paging.MAX_SIZE), total);
    }

    public CreatedAccount create(long employeeId, String username, List<String> roleCodes) {
        String normalizedUsername = username == null ? "" : username.strip();
        if (normalizedUsername.isBlank()) {
            throw new BusinessRuleException("Username is required");
        }
        if (db.count("SELECT COUNT(*) AS n FROM app_user WHERE username = ?", normalizedUsername) > 0) {
            throw new ConflictException("USERNAME_EXISTS", "That username is already in use");
        }
        requireActiveEmployee(employeeId);
        if (db.count("SELECT COUNT(*) AS n FROM app_user WHERE employee_id = ?", employeeId) > 0) {
            throw new ConflictException("ACCOUNT_EXISTS", "This employee already has an account");
        }
        List<Long> roleIds = roleIds(roleCodes);
        String temporaryPassword = temporaryPassword();
        long actor = currentUser.userId();
        long userId = db.insert("""
                INSERT INTO app_user (username, password_hash, account_type, employee_id, is_enabled,
                                      must_change_password, created_by)
                VALUES (?, ?, 'HUMAN', ?, TRUE, TRUE, ?)""",
                normalizedUsername, passwords.encode(temporaryPassword), employeeId, actor);
        replaceRoles(employeeId, roleIds, actor);
        audit.record("USER", userId, "CREATE", actor, "employeeId=" + employeeId);
        return new CreatedAccount(findAccount(userId), temporaryPassword);
    }

    public Account update(long userId, boolean enabled, List<String> roleCodes) {
        Row user = findHumanAccount(userId);
        List<Long> roleIds = roleIds(roleCodes);
        List<String> normalizedRoles = normalizeRoles(roleCodes);
        ensureHrAdminRemains(user.num("employee_id"), enabled, normalizedRoles);

        long actor = currentUser.userId();
        db.update("""
                UPDATE app_user SET is_enabled = ?, modified_at = CURRENT_TIMESTAMP(6), modified_by = ?
                WHERE user_id = ? AND account_type = 'HUMAN'""", enabled, actor, userId);
        replaceRoles(user.num("employee_id"), roleIds, actor);
        audit.record("USER", userId, "UPDATE", actor,
                "enabled=" + enabled + ", roles=" + String.join(",", normalizedRoles));
        return findAccount(userId);
    }

    public PasswordReset resetPassword(long userId) {
        findHumanAccount(userId);
        String temporaryPassword = temporaryPassword();
        long actor = currentUser.userId();
        db.update("""
                UPDATE app_user SET password_hash = ?, must_change_password = TRUE,
                    modified_at = CURRENT_TIMESTAMP(6), modified_by = ?
                WHERE user_id = ? AND account_type = 'HUMAN'""",
                passwords.encode(temporaryPassword), actor, userId);
        audit.record("USER", userId, "PASSWORD_RESET", actor, "Password change required at next login");
        return new PasswordReset(temporaryPassword);
    }

    private void replaceRoles(long employeeId, List<Long> roleIds, long actor) {
        db.update("""
                UPDATE employee_role_mapping SET is_active = FALSE, modified_at = CURRENT_TIMESTAMP(6),
                    modified_by = ? WHERE employee_id = ?""", actor, employeeId);
        for (int i = 0; i < roleIds.size(); i++) {
            db.update("""
                    INSERT INTO employee_role_mapping
                        (employee_id, role_id, is_active, created_by, modified_by, modified_at)
                    VALUES (?, ?, TRUE, ?, ?, CURRENT_TIMESTAMP(6))
                    ON DUPLICATE KEY UPDATE is_active = TRUE, modified_at = CURRENT_TIMESTAMP(6),
                        modified_by = ?""", employeeId, roleIds.get(i), actor, actor, actor);
        }
    }

    private List<Long> roleIds(List<String> roleCodes) {
        List<String> roles = normalizeRoles(roleCodes);
        if (roles.isEmpty()) {
            throw new BusinessRuleException("At least one role must be assigned");
        }
        List<Long> ids = new ArrayList<>();
        for (String code : roles) {
            Row role = db.find("SELECT role_id FROM role_master WHERE role_code = ? AND is_active = TRUE", code)
                    .orElseThrow(() -> new BusinessRuleException("Unknown or inactive role: " + code));
            ids.add(role.num("role_id"));
        }
        return ids;
    }

    private List<String> normalizeRoles(List<String> roles) {
        if (roles == null) {
            throw new BusinessRuleException("Roles are required");
        }
        Set<String> unique = new HashSet<>();
        for (String role : roles) {
            if (role == null || role.isBlank() || !unique.add(role.strip().toUpperCase(Locale.ROOT))) {
                throw new BusinessRuleException("Role names must be non-empty and unique");
            }
        }
        return unique.stream().sorted().toList();
    }

    private void ensureHrAdminRemains(long employeeId, boolean enabled, List<String> requestedRoles) {
        if (enabled && requestedRoles.contains("HR_ADMIN")) {
            return;
        }
        boolean currentlyAdmin = db.count("""
                SELECT COUNT(*) AS n FROM employee_role_mapping m
                JOIN role_master r ON r.role_id = m.role_id
                WHERE m.employee_id = ? AND m.is_active = TRUE AND r.role_code = 'HR_ADMIN'
                  AND r.is_active = TRUE""", employeeId) > 0;
        if (!currentlyAdmin) {
            return;
        }
        db.find("SELECT role_id FROM role_master WHERE role_code = 'HR_ADMIN' FOR UPDATE")
                .orElseThrow(() -> new BusinessRuleException("The HR administrator role is unavailable"));
        long otherAdmins = db.count("""
                SELECT COUNT(DISTINCT u.user_id) AS n FROM app_user u
                JOIN employee_role_mapping m ON m.employee_id = u.employee_id AND m.is_active = TRUE
                JOIN role_master r ON r.role_id = m.role_id AND r.is_active = TRUE
                WHERE u.account_type = 'HUMAN' AND u.is_enabled = TRUE
                  AND u.employee_id <> ? AND r.role_code = 'HR_ADMIN'""", employeeId);
        if (otherAdmins == 0) {
            throw new BusinessRuleException("At least one enabled HR administrator must remain");
        }
    }

    private void requireActiveEmployee(long employeeId) {
        if (db.find("""
                SELECT employee_id FROM employee
                WHERE employee_id = ? AND employment_status = 'ACTIVE' FOR UPDATE""", employeeId).isEmpty()) {
            throw new ResourceNotFoundException("Active employee not found");
        }
    }

    private Row findHumanAccount(long userId) {
        return db.find("""
                SELECT user_id, employee_id FROM app_user
                WHERE user_id = ? AND account_type = 'HUMAN' FOR UPDATE""", userId)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found"));
    }

    private Account findAccount(long userId) {
        return db.find("""
                SELECT u.user_id, u.username, u.employee_id, u.is_enabled, u.must_change_password,
                       e.employee_code, CONCAT(e.first_name, ' ', e.last_name) AS employee_name,
                       GROUP_CONCAT(r.role_code ORDER BY r.role_code SEPARATOR ',') AS role_codes
                FROM app_user u
                JOIN employee e ON e.employee_id = u.employee_id
                LEFT JOIN employee_role_mapping m ON m.employee_id = e.employee_id AND m.is_active = TRUE
                LEFT JOIN role_master r ON r.role_id = m.role_id AND r.is_active = TRUE
                WHERE u.user_id = ? AND u.account_type = 'HUMAN'
                GROUP BY u.user_id, u.username, u.employee_id, u.is_enabled, u.must_change_password,
                         e.employee_code, e.first_name, e.last_name""", userId)
                .map(UserAdministrationService::account)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found"));
    }

    private static Account account(Row row) {
        String roleCodes = row.str("role_codes");
        List<String> roles = roleCodes == null || roleCodes.isBlank() ? List.of() : List.of(roleCodes.split(","));
        return new Account(row.num("user_id"), row.str("username"), row.num("employee_id"),
                row.str("employee_code"), row.str("employee_name"), row.bool("is_enabled"),
                row.bool("must_change_password"), roles);
    }

    private static String likePattern(String query) {
        String value = query == null ? "" : query.strip();
        return "%" + value.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
    }

    private static String temporaryPassword() {
        char[] result = new char[20];
        for (int i = 0; i < result.length; i++) {
            result[i] = PASSWORD_CHARS.charAt(RANDOM.nextInt(PASSWORD_CHARS.length()));
        }
        return new String(result);
    }
}
