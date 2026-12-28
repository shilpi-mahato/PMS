
package com.pms.performance_management_system.user_management.entity;

import com.pms.performance_management_system.common.audit.BaseAuditEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import lombok.Getter;

@Entity
@Table(name = "app_user")
@Getter
public class AppUser extends BaseAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "user_id")
    private Long id;

    @Column(nullable = false, unique = true, length = 100)
    private String username;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_type", nullable = false, length = 20)
    private AccountType accountType;

    @Column(name = "employee_id")
    private Long employeeId;

    @Column(name = "is_enabled", nullable = false)
    private boolean enabled;

    @Column(name = "must_change_password", nullable = false)
    private boolean mustChangePassword;

    /**
     * Required by JPA.
     */
    protected AppUser() {
    }

    /**
     * Creates a disabled SYSTEM account for internal application use.
     */
    public static AppUser createSystemAccount(String username) {

        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException(
                    "System account username must not be blank"
            );
        }

        AppUser user = new AppUser();

        user.username = username.trim();
        user.passwordHash = "{disabled}";
        user.accountType = AccountType.SYSTEM;
        user.employeeId = null;
        user.enabled = false;
        user.mustChangePassword = false;

        return user;
    }

    public void changePassword(String passwordHash) {
        this.passwordHash = passwordHash;
        this.mustChangePassword = false;
    }

    public void requirePasswordChange(String passwordHash) {
        this.passwordHash = passwordHash;
        this.mustChangePassword = true;
    }
}
