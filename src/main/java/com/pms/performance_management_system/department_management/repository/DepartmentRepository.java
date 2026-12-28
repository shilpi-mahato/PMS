package com.pms.performance_management_system.department_management.repository;



import com.pms.performance_management_system.department_management.entity.Department;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DepartmentRepository extends JpaRepository<Department, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT d
            FROM Department d
            WHERE d.id = :departmentId
            """)
    Optional<Department> findByIdForUpdate(
            @Param("departmentId") Long departmentId
    );

    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("SELECT d FROM Department d WHERE d.id = :id")   // in DesignationRepository: Designation d
    Optional<Department> findByIdForShare(@Param("id") Long id);
}

