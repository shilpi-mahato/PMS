package com.pms.performance_management_system.performance_cycle_management.entity;

import com.pms.performance_management_system.common.exception_handling.BusinessRuleException;
import com.pms.performance_management_system.common.utiity.Codes;
import com.pms.performance_management_system.common.audit.BaseAuditEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "performance_cycle")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PerformanceCycle extends BaseAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "cycle_id")
    private Long id;

    @Column(name = "cycle_code", updatable = false)
    private String code;

    @Column(name = "cycle_name")
    private String name;

    private String description;

    @Embedded
    private CycleSchedule schedule;

    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    private CycleStatus status = CycleStatus.DRAFT;

    @Version
    private Long version;

    public PerformanceCycle(
            String name,
            String description,
            CycleSchedule schedule
    ) {
        this.code = Codes.newCode();

        change(name, description, schedule);
    }

    public void change(
            String name,
            String description,
            CycleSchedule schedule
    ) {
        ensureDraft();

        if (name == null || name.isBlank()) {
            throw new BusinessRuleException("Cycle name is required.");
        }

        if (schedule == null) {
            throw new BusinessRuleException("Cycle schedule is required.");
        }

        this.name = name.trim();
        this.description = description;
        this.schedule = schedule;
    }

    private void ensureDraft() {
        if (status != CycleStatus.DRAFT) {
            throw new BusinessRuleException(
                    "Only draft cycles can be modified."
            );
        }
    }
}