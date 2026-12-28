package com.pms.performance_management_system.designation_management.entity;



import com.pms.performance_management_system.common.audit.BaseAuditEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.Objects;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "designation_kpi")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DesignationKpi extends BaseAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "designation_kpi_id")
    private Long id;

    @Column(name = "designation_category_id", nullable = false, updatable = false)
    private Long designationCategoryId;

    @Column(name = "category_id", nullable = false, updatable = false)
    private Long categoryId;

    @Column(name = "kpi_id", nullable = false, updatable = false)
    private Long kpiId;

    @Column(name = "target_description", length = 500)
    private String targetDescription;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    public DesignationKpi(
            Long designationCategoryId,
            Long categoryId,
            Long kpiId,
            String targetDescription
    ) {
        this.designationCategoryId = Objects.requireNonNull(designationCategoryId);
        this.categoryId = Objects.requireNonNull(categoryId);
        this.kpiId = Objects.requireNonNull(kpiId);
        updateTargetDescription(targetDescription);
    }

    public void updateTargetDescription(String targetDescription) {
        String normalized = targetDescription == null ? null : targetDescription.trim();
        if (normalized != null && normalized.length() > 500) {
            throw new IllegalArgumentException("Target description cannot exceed 500 characters");
        }
        this.targetDescription = normalized == null || normalized.isEmpty() ? null : normalized;
    }

    public void activate() {
        this.active = true;
    }

    public void deactivate() {
        this.active = false;
    }
}
