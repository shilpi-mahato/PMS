package com.pms.performance_management_system.designation_management.repository;



import com.pms.performance_management_system.designation_management.entity.DesignationKpi;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DesignationKpiRepository
        extends JpaRepository<DesignationKpi, Long> {

    List<DesignationKpi> findAllByDesignationCategoryIdIn(
            List<Long> designationCategoryIds
    );
}
