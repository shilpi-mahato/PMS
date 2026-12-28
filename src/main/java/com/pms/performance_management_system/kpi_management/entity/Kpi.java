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
@Table(name = "kpi")
@AttributeOverrides({
        @AttributeOverride(
                name = "name",
                column = @Column(
                        name = "kpi_name",
                        nullable = false,
                        length = 150
                )
        ),
        @AttributeOverride(
                name = "description",
                column = @Column(
                        name = "description",
                        length = 1000
                )
        )
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Kpi extends CatalogItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "kpi_id")
    private Long id;

    @Column(name = "category_id", nullable = false, updatable = false)
    private Long categoryId;

    @Column(name = "kpi_code", nullable = false, updatable = false)
    private String code;

    public Kpi(Long categoryId, String name, String description) {
        this.categoryId = categoryId;
        this.code = Codes.newCode();
        rename(name, description);
    }
}