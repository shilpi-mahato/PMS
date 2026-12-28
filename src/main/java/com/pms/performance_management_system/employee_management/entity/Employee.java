
        package com.pms.performance_management_system.employee_management.entity;

        import jakarta.persistence.Version;
        import com.pms.performance_management_system.common.audit.BaseAuditEntity;
        import com.pms.performance_management_system.department_management.entity.Department;
        import com.pms.performance_management_system.designation_management.entity.Designation;
        import jakarta.persistence.Column;
        import jakarta.persistence.Entity;
        import jakarta.persistence.EnumType;
        import jakarta.persistence.Enumerated;
        import jakarta.persistence.FetchType;
        import jakarta.persistence.GeneratedValue;
        import jakarta.persistence.GenerationType;
        import jakarta.persistence.Id;
        import jakarta.persistence.JoinColumn;
        import jakarta.persistence.ManyToOne;
        import jakarta.persistence.Table;
        import lombok.AccessLevel;
        import lombok.Getter;
        import lombok.NoArgsConstructor;

        import java.time.LocalDate;

        @Entity
        @Table(name = "employee")
        @Getter
        @NoArgsConstructor(access = AccessLevel.PROTECTED)
        public class Employee extends BaseAuditEntity {

            @Id
            @GeneratedValue(strategy = GenerationType.IDENTITY)
            @Column(name = "employee_id")
            private Long id;

            @Column(
                    name = "employee_code",
                    nullable = false,
                    length = 30,
                    updatable = false
            )
            private String employeeCode;

            @Column(name = "first_name", nullable = false, length = 100)
            private String firstName;

            @Column(name = "last_name", nullable = false, length = 100)
            private String lastName;

            @Column(name = "email", nullable = false, length = 255)
            private String email;

            @Column(name = "phone", length = 20)
            private String phone;

            @ManyToOne(fetch = FetchType.LAZY, optional = false)
            @JoinColumn(name = "department_id", nullable = false)
            private Department department;

            @ManyToOne(fetch = FetchType.LAZY, optional = false)
            @JoinColumn(name = "designation_id", nullable = false)
            private Designation designation;

            @ManyToOne(fetch = FetchType.LAZY)
            @JoinColumn(name = "manager_id")
            private Employee manager;

            @ManyToOne(fetch = FetchType.LAZY)
            @JoinColumn(name = "tech_lead_id")
            private Employee techLead;

            @Column(name = "date_of_joining", nullable = false)
            private LocalDate dateOfJoining;

            @Enumerated(EnumType.STRING)
            @Column(name = "employment_status", nullable = false, length = 20)
            private EmploymentStatus employmentStatus = EmploymentStatus.ACTIVE;

            @Version
            @Column(name = "version", nullable = false)
            private Long version;

            public Employee(
                    String employeeCode,
                    String firstName,
                    String lastName,
                    String email,
                    String phone,
                    Department department,
                    Designation designation,
                    Employee manager,
                    Employee techLead,
                    LocalDate dateOfJoining,
                    EmploymentStatus employmentStatus
            ) {
                if (employeeCode == null || employeeCode.isBlank()) {
                    throw new IllegalArgumentException("Employee code is required.");
                }

                this.employeeCode = employeeCode.trim();
                updateDetails(
                        firstName,
                        lastName,
                        email,
                        phone,
                        department,
                        designation,
                        manager,
                        techLead,
                        dateOfJoining,
                        employmentStatus
                );
            }

            public void updateDetails(
                    String firstName,
                    String lastName,
                    String email,
                    String phone,
                    Department department,
                    Designation designation,
                    Employee manager,
                    Employee techLead,
                    LocalDate dateOfJoining,
                    EmploymentStatus employmentStatus
            ) {
                if (firstName == null || firstName.isBlank()) {
                    throw new IllegalArgumentException("First name is required.");
                }
                if (lastName == null || lastName.isBlank()) {
                    throw new IllegalArgumentException("Last name is required.");
                }
                if (email == null || email.isBlank()) {
                    throw new IllegalArgumentException("Email is required.");
                }
                if (department == null || designation == null) {
                    throw new IllegalArgumentException(
                            "Department and designation are required."
                    );
                }
                if (dateOfJoining == null || employmentStatus == null) {
                    throw new IllegalArgumentException(
                            "Joining date and employment status are required."
                    );
                }

                this.firstName = firstName.trim();
                this.lastName = lastName.trim();
                this.email = email.trim();
                this.phone = phone == null || phone.isBlank() ? null : phone.trim();
                this.department = department;
                this.designation = designation;
                this.manager = manager;
                this.techLead = techLead;
                this.dateOfJoining = dateOfJoining;
                this.employmentStatus = employmentStatus;
            }
        }