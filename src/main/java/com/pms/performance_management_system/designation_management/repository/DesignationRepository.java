package com.pms.performance_management_system.designation_management.repository;

import org.springframework.data.jpa.repository.Modifying;
import com.pms.performance_management_system.designation_management.entity.Designation;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DesignationRepository
        extends JpaRepository<Designation, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT d
            FROM Designation d
            WHERE d.id = :designationId
            """)
    Optional<Designation> findByIdForUpdate(
            @Param("designationId") Long designationId
    );

    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("SELECT d FROM Designation d WHERE d.id = :id")
    Optional<Designation> findByIdForShare(@Param("id") Long id);

    List<Designation> findByDepartment_IdAndActiveTrueOrderByName(Long departmentId);

    @Query("SELECT d.department.id FROM Designation d WHERE d.id = :designationId")
    Optional<Long> findDepartmentIdById(@Param("designationId") Long designationId);

    @Modifying
    @Query(nativeQuery = true, value = """
            UPDATE designation SET mapping_version = mapping_version + 1
            WHERE designation_id = :id AND mapping_version = :version
            """)
    int bumpMappingVersion(@Param("id") Long id, @Param("version") Long version);

    @Modifying
    @Query(nativeQuery = true,
            value = "UPDATE designation SET mapping_version = mapping_version + 1 WHERE designation_id = :id")
    int bumpMappingVersion(@Param("id") Long id);

    @Query(nativeQuery = true, value = "SELECT mapping_version FROM designation WHERE designation_id = :id")
    Long findMappingVersion(@Param("id") Long id);
}
