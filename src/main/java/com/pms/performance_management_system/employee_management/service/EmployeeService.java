package com.pms.performance_management_system.employee_management.service;

import java.util.HashSet;
import java.util.Set;
import com.pms.performance_management_system.common.exception_handling.BusinessRuleException;
import com.pms.performance_management_system.common.exception_handling.ConflictException;
import com.pms.performance_management_system.common.exception_handling.ResourceNotFoundException;
import com.pms.performance_management_system.common.audit.AuditLog;
import com.pms.performance_management_system.common.security.CurrentUser;
import com.pms.performance_management_system.common.utiity.Paging;
import com.pms.performance_management_system.department_management.entity.Department;
import com.pms.performance_management_system.department_management.repository.DepartmentRepository;
import com.pms.performance_management_system.designation_management.entity.Designation;
import com.pms.performance_management_system.designation_management.repository.DesignationRepository;
import com.pms.performance_management_system.employee_management.dto.EmployeeRequest;
import com.pms.performance_management_system.employee_management.dto.EmployeeResponse;
import com.pms.performance_management_system.employee_management.entity.Employee;
import com.pms.performance_management_system.employee_management.entity.EmploymentStatus;
import com.pms.performance_management_system.employee_management.repository.EmployeeRepository;
import com.pms.performance_management_system.kpi_management.dto.PageResponse;
import java.util.Locale;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor
public class EmployeeService {

    private final EmployeeRepository employees;
    private final DepartmentRepository departments;
    private final DesignationRepository designations;
    private final CurrentUser currentUser;
    private final AuditLog audit;

    public EmployeeResponse create(EmployeeRequest request) {
        validateRequest(request);

        String employeeCode = request.employeeCode().trim();

        if (employees.existsByEmployeeCode(employeeCode)) {
            throw new ConflictException("Employee code already exists.");
        }

        Department department = findActiveDepartment(request.departmentId());

        Designation designation = findActiveDesignation(
                request.designationId(),
                department
        );

        Employee manager = resolveReviewer(
                request.managerId(),
                null,
                "Manager"
        );

        Employee techLead = resolveReviewer(
                request.techLeadId(),
                null,
                "Tech lead"
        );

        validateDistinctReviewers(manager, techLead);

        String email = normalizeEmail(request.email());

        if (employees.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("Email address already exists.");
        }

        Employee employee = new Employee(
                employeeCode,
                request.firstName(),
                request.lastName(),
                email,
                request.phone(),
                department,
                designation,
                manager,
                techLead,
                request.dateOfJoining(),
                request.employmentStatus()
        );

        Employee saved = employees.save(employee);
        audit.record("EMPLOYEE", saved.getId(), "CREATE", currentUser.userId(), null);
        return EmployeeResponse.from(saved);
    }

    public EmployeeResponse update(Long id, EmployeeRequest request) {
        validateRequest(request);

        Employee employee = findEmployee(id);

        String requestedCode = request.employeeCode().trim();

        if (!employee.getEmployeeCode().equalsIgnoreCase(requestedCode)) {
            throw new BusinessRuleException(
                    "Employee code cannot be changed after creation."
            );
        }

        String email = normalizeEmail(request.email());

        employees.findByEmailIgnoreCase(email)
                .filter(existing -> !existing.getId().equals(id))
                .ifPresent(existing -> {
                    throw new ConflictException(
                            "Email address already belongs to another employee."
                    );
                });

        Department department = findActiveDepartment(request.departmentId());

        Designation designation = findActiveDesignation(
                request.designationId(),
                department
        );

        Employee manager = resolveReviewer(
                request.managerId(),
                id,
                "Manager"
        );

        Employee techLead = resolveReviewer(
                request.techLeadId(),
                id,
                "Tech lead"
        );

        validateDistinctReviewers(manager, techLead);
        rejectManagerLoop(id, manager);

        employee.updateDetails(
                request.firstName(),
                request.lastName(),
                email,
                request.phone(),
                department,
                designation,
                manager,
                techLead,
                request.dateOfJoining(),
                request.employmentStatus()
        );

        audit.record("EMPLOYEE", id, "UPDATE", currentUser.userId(), null);
        return EmployeeResponse.from(employee);
    }

    @Transactional(readOnly = true)
    public EmployeeResponse get(Long id) {
        return EmployeeResponse.from(findEmployee(id));
    }

    @Transactional(readOnly = true)
    public PageResponse<EmployeeResponse> list(
            String query,
            int page,
            int size
    ) {
        return list(query, null, null, null, page, size);
    }

    @Transactional(readOnly = true)
    public PageResponse<EmployeeResponse> list(
            String query,
            EmploymentStatus status,
            Long departmentId,
            Long designationId,
            int page,
            int size
    ) {
        Pageable pageable = Paging.of(
                page,
                size,
                Sort.by(Sort.Direction.ASC, "employeeCode")
        );

        String search = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        String like = "%" + search.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";

        return PageResponse.of(
                employees
                        .search(
                                like,
                                status,
                                departmentId,
                                designationId,
                                pageable
                        )
                        .map(EmployeeResponse::from)
        );
    }

    private void validateRequest(EmployeeRequest request) {
        if (request == null) {
            throw new BusinessRuleException(
                    "Employee request is required."
            );
        }

        if (request.employeeCode() == null
                || request.employeeCode().isBlank()) {
            throw new BusinessRuleException(
                    "Employee code is required."
            );
        }

        if (request.email() == null || request.email().isBlank()) {
            throw new BusinessRuleException(
                    "Employee email is required."
            );
        }

        if (request.departmentId() == null
                || request.designationId() == null) {
            throw new BusinessRuleException(
                    "Department and designation are required."
            );
        }
    }

    private Department findActiveDepartment(Long departmentId) {
        if (departmentId == null) {
            throw new BusinessRuleException("Department ID is required.");
        }

        Department department = departments.findByIdForUpdate(departmentId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Department not found."
                ));

        if (!department.isActive()) {
            throw new BusinessRuleException(
                    "Employees cannot be assigned to an inactive department."
            );
        }

        return department;
    }

    private Designation findActiveDesignation(
            Long designationId,
            Department department
    ) {
        if (designationId == null) {
            throw new BusinessRuleException("Designation ID is required.");
        }

        Designation designation = designations.findByIdForUpdate(designationId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Designation not found."
                ));

        if (!designation.isActive()) {
            throw new BusinessRuleException(
                    "Employees cannot be assigned to an inactive designation."
            );
        }

        if (!Objects.equals(
                designation.getDepartment().getId(),
                department.getId()
        )) {
            throw new BusinessRuleException(
                    "The selected designation does not belong to the selected department."
            );
        }

        return designation;
    }

    private Employee resolveReviewer(
            Long reviewerId,
            Long employeeId,
            String reviewerRole
    ) {
        if (reviewerId == null) {
            return null;
        }

        if (employeeId != null && employeeId.equals(reviewerId)) {
            throw new BusinessRuleException(
                    "An employee cannot be their own " + reviewerRole + "."
            );
        }

        Employee reviewer = employees.findById(reviewerId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        reviewerRole + " employee not found."
                ));

        if (reviewer.getEmploymentStatus() != EmploymentStatus.ACTIVE) {
            throw new BusinessRuleException(
                    "An inactive employee cannot be assigned as "
                            + reviewerRole.toLowerCase(Locale.ROOT) + "."
            );
        }

        return reviewer;
    }

    private void validateDistinctReviewers(
            Employee manager,
            Employee techLead
    ) {
        if (manager != null
                && techLead != null
                && manager.getId().equals(techLead.getId())) {
            throw new BusinessRuleException(
                    "Manager and tech lead must be different employees."
            );
        }
    }

    private void rejectManagerLoop(Long employeeId, Employee manager) {
        Set<Long> seen = new HashSet<>();
        for (Employee m = manager; m != null && seen.add(m.getId()); m = m.getManager()) {
            if (employeeId.equals(m.getId())) {
                throw new BusinessRuleException("This manager assignment would create a reporting loop.");
            }
        }
    }

    private Employee findEmployee(Long id) {
        if (id == null) {
            throw new BusinessRuleException("Employee ID is required.");
        }

        return employees.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Employee not found."
                ));
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}