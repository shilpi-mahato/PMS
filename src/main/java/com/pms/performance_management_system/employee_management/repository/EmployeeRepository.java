package com.pms.performance_management_system.employee_management.repository;

import com.pms.performance_management_system.employee_management.entity.Employee;
import com.pms.performance_management_system.employee_management.entity.EmploymentStatus;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EmployeeRepository extends JpaRepository<Employee, Long> {

    Optional<Employee> findByEmailIgnoreCase(String email);

    boolean existsByEmployeeCode(String employeeCode);

    boolean existsByEmailIgnoreCase(String email);

    @EntityGraph(attributePaths = {"department", "designation", "manager", "techLead"})
    Page<Employee> findByFirstNameContainingIgnoreCaseOrLastNameContainingIgnoreCaseOrEmployeeCodeContainingIgnoreCase(
            String firstName,
            String lastName,
            String employeeCode,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {"department", "designation", "manager", "techLead"})
    @Query("""
            SELECT e FROM Employee e
            WHERE (LOWER(e.firstName) LIKE :query ESCAPE '!'
                OR LOWER(e.lastName) LIKE :query ESCAPE '!'
                OR LOWER(e.employeeCode) LIKE :query ESCAPE '!')
              AND (:status IS NULL OR e.employmentStatus = :status)
              AND (:departmentId IS NULL OR e.department.id = :departmentId)
              AND (:designationId IS NULL OR e.designation.id = :designationId)
            """)
    Page<Employee> search(
            @Param("query") String query,
            @Param("status") EmploymentStatus status,
            @Param("departmentId") Long departmentId,
            @Param("designationId") Long designationId,
            Pageable pageable
    );
}