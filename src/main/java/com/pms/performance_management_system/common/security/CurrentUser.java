package com.pms.performance_management_system.common.security;


import com.pms.performance_management_system.common.Db.Db;
import com.pms.performance_management_system.common.Db.Row;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/** Resolves the signed-in account. Ownership checks must use this, never an id sent by the client. */
@Component
@RequiredArgsConstructor
public class CurrentUser {

    private final Db db;

    public long userId() {
        return account().num("user_id");
    }

    public long employeeId() {
        Long id = account().id("employee_id");
        if (id == null) {
            throw new AccessDeniedException("This account is not linked to an employee");
        }
        return id;
    }

    public boolean isDirector() {
        Long employeeId = account().id("employee_id");
        return employeeId != null && db.count("""
                SELECT COUNT(*) AS n
                FROM employee e
                JOIN designation d ON d.designation_id = e.designation_id
                WHERE e.employee_id = ? AND d.designation_code = 'DIRECTOR'""", employeeId) > 0;
    }

    private Row account() {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        return db.find("SELECT user_id, employee_id FROM app_user WHERE username = ?", username)
                .orElseThrow(() -> new AccessDeniedException("Unknown account"));
    }
}

