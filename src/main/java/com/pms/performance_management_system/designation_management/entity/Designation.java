package com.pms.performance_management_system.designation_management.entity;

import com.pms.performance_management_system.common.audit.BaseAuditEntity;
import com.pms.performance_management_system.department_management.entity.Department;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "designation")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Designation extends BaseAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "designation_id")
    private Long id;

    @Column(
            name = "designation_code",
            nullable = false,
            length = 30,
            updatable = false
    )
    private String code;

    @Column(name = "designation_name", nullable = false, length = 100)
    private String name;

    @Column(name = "description", length = 500)
    private String description;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "department_id", nullable = false)
    private Department department;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;
}