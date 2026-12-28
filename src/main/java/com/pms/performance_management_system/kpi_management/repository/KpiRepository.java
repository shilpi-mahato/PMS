package com.pms.performance_management_system.kpi_management.repository;



import com.pms.performance_management_system.kpi_management.entity.Kpi;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface KpiRepository extends JpaRepository<Kpi, Long> {

    Page<Kpi> findByCategoryIdAndNameContainingIgnoreCase(
            Long categoryId,
            String name,
            Pageable pageable
    );

    @Query("""
            SELECT k FROM Kpi k
            WHERE k.categoryId = :categoryId
              AND LOWER(k.name) LIKE LOWER(:query) ESCAPE '!'
              AND (:active IS NULL OR k.active = :active)
            """)
    Page<Kpi> search(
            @Param("categoryId") Long categoryId,
            @Param("query") String query,
            @Param("active") Boolean active,
            Pageable pageable
    );

    boolean existsByCategoryIdAndNameIgnoreCase(
            Long categoryId,
            String name
    );

    boolean existsByCategoryIdAndNameIgnoreCaseAndIdNot(
            Long categoryId,
            String name,
            Long id
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT k
            FROM Kpi k
            WHERE k.id = :kpiId
            """)
    Optional<Kpi> findByIdForUpdate(
            @Param("kpiId") Long kpiId
    );

    @Query("SELECT k.categoryId FROM Kpi k WHERE k.id = :kpiId")
    Optional<Long> findCategoryIdById(@Param("kpiId") Long kpiId);
}
