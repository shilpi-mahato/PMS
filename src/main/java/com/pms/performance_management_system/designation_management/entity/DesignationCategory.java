package com.pms.performance_management_system.designation_management.entity;



import com.pms.performance_management_system.common.audit.BaseAuditEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.Objects;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "designation_category")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DesignationCategory extends BaseAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "designation_category_id")
    private Long id;

    @Column(name = "designation_id", nullable = false, updatable = false)
    private Long designationId;

    @Column(name = "department_id", nullable = false, updatable = false)
    private Long departmentId;

    @Column(name = "category_id", nullable = false, updatable = false)
    private Long categoryId;

    @Column(name = "weightage", nullable = false, precision = 5, scale = 2)
    private BigDecimal weightage;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    public DesignationCategory(
            Long designationId,
            Long departmentId,
            Long categoryId,
            BigDecimal weightage
    ) {
        this.designationId = Objects.requireNonNull(designationId);
        this.departmentId = Objects.requireNonNull(departmentId);
        this.categoryId = Objects.requireNonNull(categoryId);
        updateWeightage(weightage);
    }

    public void updateWeightage(BigDecimal weightage) {
        Objects.requireNonNull(weightage, "Weightage is required");
        if (weightage.signum() <= 0
                || weightage.compareTo(BigDecimal.valueOf(100)) > 0
                || weightage.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException(
                    "Weightage must be greater than 0 and at most 100, "
                            + "with no more than two decimal places"
            );
        }
        this.weightage = weightage;
    }

    public void activate() {
        this.active = true;
    }

    public void deactivate() {
        this.active = false;
    }
}
