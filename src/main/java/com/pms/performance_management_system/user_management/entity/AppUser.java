package com.pms.performance_management_system.user_management.entity;

import jakarta.persistence.*;
import lombok.Getter;

/** Login account. Roles are linked to the employee, not stored here. */
@Entity
@Table(name = "app_user")
@Getter
public class AppUser {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "user_id")
    private Long id;

    @Column(nullable = false, unique = true)
    private String username;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Column(name = "employee_id")
    private Long employeeId;

    @Column(name = "is_enabled", nullable = false)
    private boolean enabled;
}
