package com.pms.performance_management_system.designation_management.repository;

import com.pms.performance_management_system.designation_management.entity.DesignationCategory;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DesignationCategoryRepository
        extends JpaRepository<DesignationCategory, Long> {

    List<DesignationCategory> findAllByDesignationId(Long designationId);
}
