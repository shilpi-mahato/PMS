package com.pms.performance_management_system.kpi_management.entity;

import com.pms.performance_management_system.common.audit.BaseAuditEntity;
import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.Version;
import lombok.Getter;

@Getter
@MappedSuperclass
public abstract class CatalogItem extends BaseAuditEntity {

    @Column(nullable = false)
    private String name;

    @Column(name = "description")
    private String description;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Version
    private Long version;

    public void rename(String name, String description) {
        this.name = name.trim();
        this.description = description;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}