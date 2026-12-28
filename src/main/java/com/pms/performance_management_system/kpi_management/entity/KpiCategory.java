package com.pms.performance_management_system.kpi_management.entity;

import com.pms.performance_management_system.common.utiity.Codes;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "kpi_category")
@AttributeOverrides({
        @AttributeOverride(
                name = "name",
                column = @Column(
                        name = "category_name",
                        nullable = false,
                        length = 100
                )
        ),
        @AttributeOverride(
                name = "description",
                column = @Column(
                        name = "description",
                        length = 500
                )
        )
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class KpiCategory extends CatalogItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "category_id")
    private Long id;

    @Column(name = "department_id", nullable = false, updatable = false)
    private Long departmentId;

    @Column(name = "category_code", nullable = false, updatable = false)
    private String code;

    public KpiCategory(Long departmentId, String name, String description) {
        this.departmentId = departmentId;
        this.code = Codes.newCode();
        rename(name, description);
    }
}