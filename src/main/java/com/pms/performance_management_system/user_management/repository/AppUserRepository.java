package com.pms.performance_management_system.user_management.repository;

import com.pms.performance_management_system.user_management.entity.AppUser;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {

    Optional<AppUser> findByUsername(String username);

    @Query(nativeQuery = true, value = """
            SELECT must_change_password
            FROM app_user
            WHERE username = :username
            """)
    Boolean mustChangePasswordByUsername(@Param("username") String username);

    @Query(nativeQuery = true, value = """
            SELECT r.role_code
            FROM employee_role_mapping m
            JOIN role_master r ON r.role_id = m.role_id AND r.is_active = TRUE
            WHERE m.employee_id = :employeeId AND m.is_active = TRUE
            UNION
            SELECT authority
            FROM vw_employee_permission
            WHERE employee_id = :employeeId
            """)
    List<String> findAuthorities(@Param("employeeId") Long employeeId);

    @Query(nativeQuery = true, value = """
        SELECT COUNT(*) FROM employee
        WHERE employee_id = :employeeId AND employment_status = 'ACTIVE'
        """)
    long countActiveEmployee(@Param("employeeId") Long employeeId);
}
