package com.pms.performance_management_system.kpi_management.repository;




import com.pms.performance_management_system.kpi_management.dto.DepartmentOption;
import com.pms.performance_management_system.kpi_management.entity.KpiCategory;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface KpiCategoryRepository extends JpaRepository<KpiCategory, Long> {

    Page<KpiCategory> findByDepartmentIdAndNameContainingIgnoreCase(
            Long departmentId,
            String name,
            Pageable pageable
    );

    @Query("""
            SELECT c FROM KpiCategory c
            WHERE c.departmentId = :departmentId
              AND LOWER(c.name) LIKE LOWER(:query) ESCAPE '!'
              AND (:active IS NULL OR c.active = :active)
            """)
    Page<KpiCategory> search(
            @Param("departmentId") Long departmentId,
            @Param("query") String query,
            @Param("active") Boolean active,
            Pageable pageable
    );

    boolean existsByDepartmentIdAndNameIgnoreCase(
            Long departmentId,
            String name
    );

    boolean existsByDepartmentIdAndNameIgnoreCaseAndIdNot(
            Long departmentId,
            String name,
            Long id
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT c
            FROM KpiCategory c
            WHERE c.id = :categoryId
            """)
    Optional<KpiCategory> findByIdForUpdate(
            @Param("categoryId") Long categoryId
    );

    @Query(nativeQuery = true, value = """
            SELECT department_id AS id, department_name AS name
            FROM department
            WHERE is_active = TRUE
            ORDER BY department_name
            """)
    List<DepartmentOption> findActiveDepartments();

    /** Reads only the parent id, without loading the entity (see KpiLibraryService). */
    @Query("SELECT c.departmentId FROM KpiCategory c WHERE c.id = :categoryId")
    Optional<Long> findDepartmentIdById(@Param("categoryId") Long categoryId);

}
