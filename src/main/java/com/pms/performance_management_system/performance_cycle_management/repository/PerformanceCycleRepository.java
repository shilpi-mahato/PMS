
package com.pms.performance_management_system.performance_cycle_management.repository;

import com.pms.performance_management_system.performance_cycle_management.entity.PerformanceCycle;
import com.pms.performance_management_system.performance_cycle_management.entity.CycleStatus;
import java.time.LocalDate;
import java.util.List;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PerformanceCycleRepository
        extends JpaRepository<PerformanceCycle, Long> {

    Page<PerformanceCycle> findByNameContainingIgnoreCase(
            String name,
            Pageable pageable
    );

    @Query("""
            SELECT c FROM PerformanceCycle c
            WHERE LOWER(c.name) LIKE LOWER(:query) ESCAPE '!'
              AND (:status IS NULL OR c.status = :status)
            """)
    Page<PerformanceCycle> search(
            @Param("query") String query,
            @Param("status") CycleStatus status,
            Pageable pageable
    );

    @Query(value = """
            SELECT ec.cycle_id, ec.progress_status, COUNT(*)
            FROM employee_cycle ec
            WHERE ec.removed_at IS NULL AND ec.cycle_id IN (:cycleIds)
            GROUP BY ec.cycle_id, ec.progress_status
            """, nativeQuery = true)
    List<Object[]> findProgressCounts(@Param("cycleIds") List<Long> cycleIds);

    @Query("""
            SELECT COUNT(c)
            FROM PerformanceCycle c
            WHERE (:ignoreId IS NULL OR c.id <> :ignoreId)
              AND c.schedule.periodStart <= :end
              AND c.schedule.periodEnd >= :start
            """)
    long countOverlapping(
            @Param("start") LocalDate start,
            @Param("end") LocalDate end,
            @Param("ignoreId") Long ignoreId
    );

    /**
     * Locks every cycle row (there are only a few). While the lock is held no other request can
     * add or change a cycle, so the overlap check cannot be beaten by a second request.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM PerformanceCycle c")
    List<PerformanceCycle> findAllForUpdate();

    @Modifying
    @Query(nativeQuery = true,
            value = "DELETE FROM cycle_reviewer_override WHERE cycle_id = :cycleId")
    void deleteReviewerOverrides(@Param("cycleId") Long cycleId);
}
