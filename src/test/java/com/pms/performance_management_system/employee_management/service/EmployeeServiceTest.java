package com.pms.performance_management_system.employee_management.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pms.performance_management_system.common.exception_handling.BusinessRuleException;
import com.pms.performance_management_system.common.exception_handling.ConflictException;
import com.pms.performance_management_system.common.exception_handling.ResourceNotFoundException;
import com.pms.performance_management_system.common.audit.AuditLog;
import com.pms.performance_management_system.common.security.CurrentUser;
import com.pms.performance_management_system.department_management.entity.Department;
import com.pms.performance_management_system.department_management.repository.DepartmentRepository;
import com.pms.performance_management_system.designation_management.entity.Designation;
import com.pms.performance_management_system.designation_management.repository.DesignationRepository;
import com.pms.performance_management_system.employee_management.dto.EmployeeRequest;
import com.pms.performance_management_system.employee_management.dto.EmployeeResponse;
import com.pms.performance_management_system.employee_management.entity.Employee;
import com.pms.performance_management_system.employee_management.entity.EmploymentStatus;
import com.pms.performance_management_system.employee_management.repository.EmployeeRepository;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;

import java.util.List;

import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;


@ExtendWith(MockitoExtension.class)
class EmployeeServiceTest {

    @Mock
    private EmployeeRepository employees;

    @Mock
    private DepartmentRepository departments;

    @Mock
    private DesignationRepository designations;

    @Mock
    private CurrentUser currentUser;

    @Mock
    private AuditLog audit;

    @Mock
    private Department department;

    @Mock
    private Designation designation;

    private EmployeeService service;

    @BeforeEach
    void setUp() {
        service = new EmployeeService(
                employees,
                departments,
                designations,
                currentUser,
                audit
        );
    }

    @Test
    void createsEmployeeSuccessfully() {
        mockActiveDepartmentAndDesignation();

        when(department.getName()).thenReturn("Engineering");
        when(designation.getId()).thenReturn(20L);
        when(designation.getName()).thenReturn("Developer");

        when(employees.save(any(Employee.class)))
                .thenAnswer(invocation -> {
                    Employee employee = invocation.getArgument(0);
                    ReflectionTestUtils.setField(employee, "id", 1L);
                    return employee;
                });

        EmployeeResponse response = service.create(validRequest());

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.employeeCode()).isEqualTo("EMP-001");
        assertThat(response.email()).isEqualTo("employee@example.com");
        assertThat(response.employmentStatus())
                .isEqualTo(EmploymentStatus.ACTIVE);

        verify(employees).save(any(Employee.class));
    }

    @Test
    void rejectsDuplicateEmployeeCode() {
        when(employees.existsByEmployeeCode("EMP-001"))
                .thenReturn(true);

        assertThatThrownBy(() -> service.create(validRequest()))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Employee code already exists");

        verify(employees, never()).save(any(Employee.class));
    }

    @Test
    void rejectsDuplicateEmail() {
        mockActiveDepartmentAndDesignation();

        when(employees.existsByEmailIgnoreCase("employee@example.com"))
                .thenReturn(true);

        assertThatThrownBy(() -> service.create(validRequest()))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Email address already exists");

        verify(employees, never()).save(any(Employee.class));
    }

    @Test
    void rejectsEmployeeWhenDepartmentDoesNotExist() {
        when(departments.findByIdForUpdate(10L))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(validRequest()))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Department not found");

        verify(employees, never()).save(any(Employee.class));
    }

    @Test
    void rejectsInactiveDepartment() {
        when(departments.findByIdForUpdate(10L))
                .thenReturn(Optional.of(department));

        when(department.isActive()).thenReturn(false);

        assertThatThrownBy(() -> service.create(validRequest()))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("inactive department");

        verify(employees, never()).save(any(Employee.class));
    }

    @Test
    void rejectsDesignationFromAnotherDepartment() {
        Department anotherDepartment =
                org.mockito.Mockito.mock(Department.class);

        when(departments.findByIdForUpdate(10L))
                .thenReturn(Optional.of(department));
        when(department.isActive()).thenReturn(true);
        when(department.getId()).thenReturn(10L);

        when(designations.findByIdForUpdate(20L))
                .thenReturn(Optional.of(designation));
        when(designation.isActive()).thenReturn(true);
        when(designation.getDepartment()).thenReturn(anotherDepartment);
        when(anotherDepartment.getId()).thenReturn(99L);

        assertThatThrownBy(() -> service.create(validRequest()))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("does not belong");

        verify(employees, never()).save(any(Employee.class));
    }

    @Test
    void rejectsInactiveReviewer() {
        mockActiveDepartmentAndDesignation();

        Employee inactiveReviewer =
                org.mockito.Mockito.mock(Employee.class);

        when(employees.findById(30L))
                .thenReturn(Optional.of(inactiveReviewer));

        when(inactiveReviewer.getEmploymentStatus())
                .thenReturn(EmploymentStatus.INACTIVE);

        EmployeeRequest request = requestWithReviewers(30L, null);

        assertThatThrownBy(() -> service.create(request))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("inactive employee");

        verify(employees, never()).save(any(Employee.class));
    }

    @Test
    void rejectsSameManagerAndTechLead() {
        mockActiveDepartmentAndDesignation();

        Employee reviewer =
                org.mockito.Mockito.mock(Employee.class);

        when(employees.findById(30L))
                .thenReturn(Optional.of(reviewer));

        when(reviewer.getEmploymentStatus())
                .thenReturn(EmploymentStatus.ACTIVE);

        when(reviewer.getId()).thenReturn(30L);

        EmployeeRequest request = requestWithReviewers(30L, 30L);

        assertThatThrownBy(() -> service.create(request))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("must be different");

        verify(employees, never()).save(any(Employee.class));
    }

    @Test
    void rejectsEmployeeAsTheirOwnManagerDuringUpdate() {
        Employee existingEmployee = existingEmployee(1L);

        when(employees.findById(1L))
                .thenReturn(Optional.of(existingEmployee));

        mockActiveDepartmentAndDesignation();

        EmployeeRequest request = requestWithReviewers(1L, null);

        assertThatThrownBy(() -> service.update(1L, request))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("cannot be their own Manager");

        verify(employees, never()).save(any(Employee.class));
    }

    @Test
    void rejectsEmployeeCodeChangeDuringUpdate() {
        Employee existingEmployee = existingEmployee(1L);

        when(employees.findById(1L))
                .thenReturn(Optional.of(existingEmployee));

        EmployeeRequest request = new EmployeeRequest(
                "EMP-999",
                "Updated",
                "Employee",
                "updated@example.com",
                null,
                10L,
                20L,
                null,
                null,
                LocalDate.of(2025, 1, 1),
                EmploymentStatus.ACTIVE
        );

        assertThatThrownBy(() -> service.update(1L, request))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("cannot be changed");

        verify(employees, never()).save(any(Employee.class));
    }

    @Test
    void throwsNotFoundWhenEmployeeDoesNotExist() {
        when(employees.findById(99L))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Employee not found");
    }

    private void mockActiveDepartmentAndDesignation() {
        when(departments.findByIdForUpdate(10L))
                .thenReturn(Optional.of(department));

        when(department.isActive()).thenReturn(true);
        when(department.getId()).thenReturn(10L);

        when(designations.findByIdForUpdate(20L))
                .thenReturn(Optional.of(designation));

        when(designation.isActive()).thenReturn(true);
        when(designation.getDepartment()).thenReturn(department);
    }

    private EmployeeRequest validRequest() {
        return requestWithReviewers(null, null);
    }

    private EmployeeRequest requestWithReviewers(
            Long managerId,
            Long techLeadId
    ) {
        return new EmployeeRequest(
                "EMP-001",
                "Test",
                "Employee",
                "employee@example.com",
                "9876543210",
                10L,
                20L,
                managerId,
                techLeadId,
                LocalDate.of(2025, 1, 1),
                EmploymentStatus.ACTIVE
        );
    }

    private Employee existingEmployee(Long id) {
        Employee employee = new Employee(
                "EMP-001",
                "Test",
                "Employee",
                "employee@example.com",
                null,
                department,
                designation,
                null,
                null,
                LocalDate.of(2025, 1, 1),
                EmploymentStatus.ACTIVE
        );

        ReflectionTestUtils.setField(employee, "id", id);

        return employee;
    }

    @Test
    void updatesEmployeeSuccessfully() {
        Employee existingEmployee = existingEmployee(1L);

        when(employees.findById(1L))
                .thenReturn(Optional.of(existingEmployee));

        when(employees.findByEmailIgnoreCase("updated@example.com"))
                .thenReturn(Optional.empty());

        mockActiveDepartmentAndDesignation();

        when(department.getName()).thenReturn("Engineering");
        when(designation.getId()).thenReturn(20L);
        when(designation.getName()).thenReturn("Developer");

        EmployeeRequest request = new EmployeeRequest(
                "EMP-001",
                "Updated",
                "Employee",
                "updated@example.com",
                "9876543210",
                10L,
                20L,
                null,
                null,
                LocalDate.of(2025, 1, 1),
                EmploymentStatus.ACTIVE
        );

        EmployeeResponse response = service.update(1L, request);

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.employeeCode()).isEqualTo("EMP-001");
        assertThat(response.email()).isEqualTo("updated@example.com");
        assertThat(response.employmentStatus())
                .isEqualTo(EmploymentStatus.ACTIVE);
    }

    @Test
    void rejectsDuplicateEmailDuringUpdate() {
        Employee existingEmployee = existingEmployee(1L);
        Employee anotherEmployee = org.mockito.Mockito.mock(Employee.class);

        when(employees.findById(1L))
                .thenReturn(Optional.of(existingEmployee));

        when(employees.findByEmailIgnoreCase("existing@example.com"))
                .thenReturn(Optional.of(anotherEmployee));

        EmployeeRequest request = new EmployeeRequest(
                "EMP-001",
                "Updated",
                "Employee",
                "existing@example.com",
                null,
                10L,
                20L,
                null,
                null,
                LocalDate.of(2025, 1, 1),
                EmploymentStatus.ACTIVE
        );

        assertThatThrownBy(() -> service.update(1L, request))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("already belongs to another employee");
    }

    @Test
    void rejectsReviewerWhenEmployeeDoesNotExist() {
        mockActiveDepartmentAndDesignation();

        when(employees.findById(30L))
                .thenReturn(Optional.empty());

        EmployeeRequest request = requestWithReviewers(30L, null);

        assertThatThrownBy(() -> service.create(request))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Manager employee not found");

        verify(employees, never()).save(any(Employee.class));
    }


    @Test
    void rejectsInactiveDesignation() {
        when(departments.findByIdForUpdate(10L))
                .thenReturn(Optional.of(department));

        when(department.isActive()).thenReturn(true);

        when(designations.findByIdForUpdate(20L))
                .thenReturn(Optional.of(designation));

        when(designation.isActive()).thenReturn(false);

        assertThatThrownBy(() -> service.create(validRequest()))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("inactive designation");

        verify(employees, never()).save(any(Employee.class));
    }

    @Test
    void listsEmployeesWithSearchAndPagination() {
        when(employees.search(
                        eq("%test%"),
                        isNull(),
                        isNull(),
                        isNull(),
                        any(Pageable.class)
                ))
                .thenReturn(new PageImpl<>(List.of()));

        var response = service.list("Test", 0, 10);

        assertThat(response).isNotNull();

        verify(employees).search(
                        eq("%test%"),
                        isNull(),
                        isNull(),
                        isNull(),
                        any(Pageable.class)
                );
    }

}
