Performance Management System (PMS) - Backend Documentation
Document basis: This document describes the backend source contained in the supplied performance-management-system.zip (reviewed 28 December 2026). It documents implemented packages, API routes, configuration, persistence, security and workflows. It does not claim that every feature has passed a live deployment test. Confirm environment-specific values and run the verification commands before release.

1. Project overview
The Performance Management System is a RESTful backend for managing employee appraisal cycles. HR configures KPI categories and KPIs, maps them to designations, creates appraisal cycles and assigns reviewers. Employees submit self-appraisals; assigned reviewers complete L1, L2 and the later-added L3 stages. HR manages cycle operations, releases results and accesses reports.
Main capabilities
- Authentication, JWT-based access and user administration.
- HR Access Control management using the existing RBAC tables.
- KPI category and KPI library management.
- Designation-to-category/KPI mapping with weightages.
- Employee and department data management.
- Appraisal cycle creation, editing, launch preview and launch.
- Reviewer assignment, including spreadsheet import/export.
- Self-appraisal, additional KPI requests and reviewer decisions.
- L1, L2 and L3 review stages.
- Draft saving, submission, reopening and deadline handling.
- Cycle progress, result release and closing.
- Reports, score distribution and Excel export.
- Notifications and audit history.
2. Technology stack
Area	Technology
Language	Java 17
Framework	Spring Boot 4.2.1
REST	Spring WebMVC
Persistence	Spring Data JPA / Hibernate
Database	MySQL
Schema migration	Flyway with MySQL support
Authentication/security	Spring Security, OAuth2 Resource Server support, JWT
Validation	Jakarta Bean Validation / Spring Validation
Email	Spring Boot Mail
Excel processing	Apache POI OOXML 5.4.0
Boilerplate reduction	Lombok
Monitoring	Spring Boot Actuator
Testing	Spring Boot Starter Test, H2 test dependency, Spring test/security/data/JPA/Flyway test support
Build	Maven
Coverage	JaCoCo 0.8.14
3. Backend architecture
The application follows a feature-oriented layered architecture:
- Controller: HTTP endpoints, request binding, validation and response mapping.
- Service: business rules, orchestration and transaction boundaries.
- Repository: database access through Spring Data JPA or focused JDBC queries.
- Entity/domain: persistence models and workflow/scoring concepts.
- DTO: request and response contracts, keeping persistence entities out of API responses.
- Common: cross-cutting security, configuration, audit, exceptions and utilities.
Package map
Base package: com.pms.performance_management_system
Package	Responsibility
authentication	Login, current-user information, logout, password change and login-attempt handling
user_management	User accounts, roles and password administration
access_control	HR-only employee role assignment, role/resource master data, and permission mapping over existing RBAC tables
employee_management	Employee CRUD and employment status
department_management	Department entity and repository integration
designation_management	Designation lookup and designation KPI mapping
kpi_management	Department KPI categories and KPI library
performance_cycle_management	Cycle master, schedule, status and cycle CRUD
appraisal	Employee-cycle workflow, reviews, reviewer assignment, launch, deadlines, reports and scoring
notification	In-app notifications and email sending
common/security	JWT, current user, user-details loading and security error handling
common/audit	Auditing context, audit entities/history and audit endpoints
common/exception_handling	Coded exceptions and centralized API error handling
common/configuration	Security, application properties, scheduling, time and development seeding
common/enumerations	Shared role enumeration
common/utiity	Shared codes, paging and version utilities (package spelling as present in source)
common/Db	JDBC database helper and row abstraction (package spelling as present in source)
Application entry point
PerformanceManagementSystemApplication.java is the Spring Boot application entry point. Start-up configuration is supplied through application.properties and the optional dev profile.
4. Roles and access model
The backend uses authenticated principals and server-side authorization. Frontend menu visibility is not an authorization boundary.
Actor	Main responsibilities
HR / administrative users	Manage KPI library and mappings, employees/users as permitted, cycles, reviewer assignments, deadlines, reopen operations, release, close and reports
Employee	View own appraisal, save/submit own self-review, request an additional KPI and view released results
L1 reviewer	Review assigned employees after their self-review; decide additional KPI requests where assigned
L2 reviewer	Review assigned employees after L1
L3 reviewer	Complete the later-added third review stage for assigned employees
The exact authority names and endpoint-level annotations are defined in SecurityConfig and the relevant controllers/services. Access must be checked on the server for both role and record ownership/assignment. Do not assume a user can access a record merely because its identifier is known. Access Control endpoints require `HR_ADMIN` and the matching `ACCESS_CONTROL:VIEW`, `CREATE`, or `EDIT` permission; L1/L2/L3 reviewers remain assignment-based and are not permanent RBAC roles.
5. Authentication and security
Authentication flow
1. Client submits credentials to POST /api/v1/auth/login.
2. Backend validates the account and password.
3. Successful authentication returns a login response containing the token and user information.
4. Client sends the token on protected requests using Authorization: Bearer <token>.
5. GET /api/v1/auth/me returns the authenticated user's current identity information.
6. Logout revokes the current token through the backend token-revocation mechanism.
Security mechanisms present in the source
- Spring Security filter chain and authenticated request handling.
- JWT token service and configurable token lifetime.
- Password hashing through the configured authentication stack.
- Role/authority checks at controller/service boundaries.
- Current-user abstraction for retrieving the authenticated actor.
- Token revocation persistence (Flyway migration V17).
- Login attempt tracking (Flyway migration V22).
- Password change and administrative password reset flows.
- CORS origin externalized through configuration.
- Centralized authentication/authorization error handling.
Security notes
- Use a long, random, private JWT_SECRET outside source control.
- Use HTTPS outside local development.
- Keep DB and SMTP credentials in environment variables or a secret manager.
- Do not log bearer tokens, passwords, or appraisal comments.
- Review token storage and cookie policy together with the frontend before production deployment.
- Verify all endpoint authorities and ownership checks during security testing.
6. Configuration and environment variables
The default configuration reads database and security settings from environment variables.
Variable	Purpose	Example / guidance
DB_URL	JDBC connection URL	jdbc:mysql://localhost:3306/pms?createDatabaseIfNotExist=true for local development
DB_USER	Database username	Local database account
DB_PASSWORD	Database password	Keep secret; never commit
JWT_SECRET	JWT signing secret	Use a strong random secret of sufficient length
CORS_ORIGIN	Allowed frontend origin	http://localhost:5173 for local Vite
MAIL_ENABLED	Enable real email sending	true or false; defaults to false
MAIL_FROM	Sender email address	Defaults to no-reply@example.com
SPRING_MAIL_HOST	SMTP server hostname	Required for real email
SPRING_MAIL_PORT	SMTP server port	Provider-specific
SPRING_MAIL_USERNAME	SMTP username	Secret where applicable
SPRING_MAIL_PASSWORD	SMTP password/app password	Keep secret
Profiles
- application.properties: shared configuration. Hibernate schema mode is validate; Flyway is enabled; SQL display is disabled; multipart upload limits are 2 MB.
- application-dev.properties: development defaults for the local MySQL URL, local frontend CORS origin and application logging. Database username/password still come from environment variables.
- Production uses the shared application.properties and should activate the `prod` profile in Railway. The first-admin bootstrap variables and behavior are documented in the root project's `PROJECT_DOCUMENTATION.md`.
Activate the development profile with:
$env:SPRING_PROFILES_ACTIVE = "dev"
Do not use the development JWT fallback or development settings as production secrets/configuration.
7. Database and schema management
Database strategy
- MySQL is the configured runtime database.
- Flyway owns schema creation and incremental changes.
- Hibernate uses ddl-auto=validate; it validates the schema rather than creating or updating production tables.
- JPA Open Session in View is disabled.
- Migration scripts are located in src/main/resources/db/migration.
Migration history present in the supplied source
Migration	Purpose inferred from migration name
V1	Master tables
V2	KPI tables
V3	Cycle tables
V4	Evaluation tables
V5	Support tables
V6	RBAC tables
V7	RBAC reference data
V8	Initial reference data
V9	Add L3 calibration/review stage
V10	Seed POC library and mappings
V11	Incremental fixes
V12	L3 requirements and KPI versioning
V13	Cycle versioning
V14	L3 scoring method at cycle level
V15	Employee resource permissions
V16	Workflow columns
V17	Revoke access tokens
V18	User accounts and first-login password
V19	Move L3 scoring method to evaluation
V20	Restore overall L3 draft method
V21	Index L3 reviewer work queue
V22	Login attempts
V23	Allow unweighted additional KPIs
V24	Complete Access Control reference data and system-resource safeguards
V25	Add custom KPI request fields, queue indexes, and HR review permissions
Always inspect migration SQL before applying it to an existing database. Back up production data before migration and test upgrades against a copy of the current schema/data.
Main data concepts
The schema and entities cover these logical areas:
- Departments, designations and employees.
- Application users, roles and permissions.
- KPI categories and KPIs.
- Designation category mappings and designation KPI selections.
- Performance cycles and their deadlines/status.
- Employee-cycle records and copied KPI snapshots.
- KPI requests and reviewer decisions.
- Evaluations and KPI-level ratings/comments.
- Notifications, audit history, login attempts and revoked tokens.
The exact physical columns and foreign keys are defined by the entity mappings and Flyway SQL. Use those files as the source of truth when generating an ER diagram or database dictionary.
8. Main business workflows
8.1 KPI library
HR manages department-specific KPI categories and the KPIs belonging to each category. The API supports listing departments, listing categories/KPIs, creating and updating entries, deactivation and reactivation. Deactivation is used instead of physically deleting records that may be referenced by historical cycles.
8.2 Designation mapping
HR selects categories and KPIs for a designation. Category weightages are validated by the mapping service. The mapping is used when an appraisal cycle is launched to create employee-specific KPI snapshots. Changes to the master mapping should not mutate already-launched cycle snapshots.
8.3 Cycle setup and launch
HR creates a cycle with a review schedule. Before launch, the launch-preview endpoint returns the planned inclusion/exclusion and validation information. Launch validates employee eligibility, reviewer assignment and designation mapping requirements, then creates employee-cycle data and copies the relevant KPI configuration for the running cycle.
8.4 Review stages
The supplied implementation includes self-review and the staged reviewer workflow, including L1, L2 and the later-added L3 stage. A reviewer should only act on employees assigned to them and only after the preceding workflow stage is complete. Draft operations save work without final submission; submit operations finalize the relevant evaluation according to workflow rules.
8.5 Additional KPI requests
An employee can request an additional KPI from the available options with a reason. The assigned L1 reviewer makes an approval/rejection decision with a comment. Approved additional KPIs are associated with the employee's cycle record. This existing workflow remains separate from custom KPI proposals.
8.6 Custom KPI requests
During goal setting, an employee can submit multiple distinct proposals for KPIs not in the existing library and view their statuses and HR review comments. Pending proposals with substantially identical names are blocked for the same employee-cycle. Only HR Admin can review the dedicated queue. Approval requires an active category in the employee's department; it reuses an equivalent KPI in that category or creates one, then adds it to only the requesting employee's current `employee_cycle_kpi` snapshot transactionally. Rejection retains its review comment, reviewer, timestamp, and audit history. The nightly job expires only existing-KPI requests; custom proposals remain pending until HR decides them.
8.7 Deadlines and background processing
The appraisal package contains deadline services and DeadlineJob. The job processes overdue workflow stages according to the configured business rules. Review deadline extensions and reopen actions are handled through cycle operations and are expected to be audited.
8.7 HR release and cycle close
The cycle operations API exposes release and close operations. Release is the transition that makes results available to employees; close makes the cycle read-only. Release is enforced by the backend and cannot be bypassed with an `allowIncomplete` parameter. Every eligible employee must have submitted Self, L1, L2, and L3 evaluations with valid scores, and the final rating must match the L3 score. Incomplete or missed reviews block release with a conflict response identifying pending stages. The frontend also disables the release action while the cycle is not ready, but the backend remains authoritative.
9. Scoring model
The appraisal domain contains scoring functionality in appraisal/domain/Scoring.java and stage definitions in appraisal/domain/Stage.java. KPI-level ratings/comments are stored as evaluation data and scores are calculated by the domain/service layer.

For KPI-wise scoring, average the KPI ratings in each category, multiply by that category's weightage, sum the category contributions, and round to two decimal places. L3 additionally supports `KPI_WISE` (default) and `OVERALL` scoring. The method is saved on the L3 evaluation; KPI-wise mode rates every KPI, while overall mode accepts one whole-number score and an overall comment. The frontend confirms before clearing the current method's entries when the reviewer switches modes.
10. REST API reference
Base URL: http://localhost:8080

API prefix: /api/v1

Protected endpoints require a valid bearer token unless explicitly configured otherwise. Request/response fields and role restrictions are defined by each controller's DTOs and annotations.
10.1 Authentication - /api/v1/auth
Method	Endpoint	Purpose
POST	/login	Authenticate and obtain token
GET	/me	Get current authenticated user
POST	/logout	Revoke/logout current token
POST	/change-password	Change current user's password
10.2 KPI library - /api/v1
Method	Endpoint	Purpose
GET	/departments	List departments for KPI setup
GET	/departments/{id}/categories	List department categories (paged)
POST	/departments/{id}/categories	Create category
PUT	/categories/{id}	Update category
DELETE	/categories/{id}	Deactivate category
PATCH	/categories/{id}/reactivate	Reactivate category
GET	/categories/{id}/kpis	List KPIs under category (paged)
POST	/categories/{id}/kpis	Create KPI
PUT	/kpis/{id}	Update KPI
DELETE	/kpis/{id}	Deactivate KPI
PATCH	/kpis/{id}/reactivate	Reactivate KPI
10.3 Designations and mappings
Method	Endpoint	Purpose
GET	/api/v1/designations?departmentId={id}	List designations for a department
GET	/api/v1/designations/{designationId}/kpi-mapping	Read designation KPI mapping
PUT	/api/v1/designations/{designationId}/kpi-mapping	Replace designation KPI mapping
10.4 Employees - /api/v1/employees
Method	Endpoint	Purpose
GET	/	List employees (paged/filtered)
POST	/	Create employee
GET	/{id}	Get employee
PUT	/{id}	Update employee

All employee master endpoints require the `HR_ADMIN` role in addition to the corresponding `EMPLOYEE:VIEW`, `EMPLOYEE:CREATE`, or `EMPLOYEE:EDIT` permission. Employee permissions alone do not permit access to another employee's record.

10.5 Cycles - /api/v1/cycles
Method	Endpoint	Purpose
GET	/	List cycles
POST	/	Create cycle
GET	/{id}	Get cycle
PUT	/{id}	Update cycle
DELETE	/{id}	Delete cycle where business rules permit
10.6 Cycle operations - /api/v1
Method	Endpoint	Purpose
GET	/cycles/{id}/launch-preview	Preview launch eligibility and issues
POST	/cycles/{id}/launch	Launch cycle
GET	/cycles/{id}/reviewers	List reviewer assignments
PUT	/cycles/{id}/reviewers/{employeeId}	Assign/update reviewers for employee
GET	/cycles/{id}/reviewers/export	Export reviewer assignments
POST	/cycles/{id}/reviewers/import	Import reviewer assignments (multipart file field file)
GET	/cycles/{id}/progress	Get cycle progress and stage counts
POST	/cycles/{id}/extend	Extend cycle deadlines
POST	/employee-cycles/{id}/reopen	Reopen an evaluation stage with reason
POST	/cycles/{id}/release	Release appraisal results
POST	/cycles/{id}/close	Close cycle
10.7 Appraisals and reviews - /api/v1
Method	Endpoint	Purpose
GET	/my/appraisals	List current employee's appraisals
GET	/my/appraisals/{id}	Get own appraisal details
PUT	/my/appraisals/{id}/draft	Save own self-review draft
POST	/my/appraisals/{id}/submit	Submit own self-review
GET	/my/appraisals/{id}/kpi-options	List additional KPI options
POST	/my/appraisals/{id}/kpi-requests	Request additional KPI
GET	/my/appraisals/{employeeCycleId}/custom-kpi-categories	List active KPI categories for a custom proposal
GET	/my/appraisals/{employeeCycleId}/custom-kpi-requests	List the employee's custom request history
POST	/my/appraisals/{employeeCycleId}/custom-kpi-requests	Submit a custom KPI proposal during goal setting (HTTP 201)
GET	/reviews/pending	List reviews assigned to current reviewer
GET	/reviews/kpi-requests	List KPI requests awaiting reviewer decision
POST	/reviews/kpi-requests/{id}/decision	Approve/reject KPI request
GET	/kpi-requests/custom	List pending custom KPI proposals for HR Admin
POST	/kpi-requests/custom/{requestId}/decision	Approve/reject a proposal (HTTP 204)
GET	/reviews/{id}/{stage}	Get assigned appraisal for a stage
PUT	/reviews/{id}/{stage}/draft	Save reviewer draft
POST	/reviews/{id}/{stage}/submit	Submit reviewer evaluation
The {stage} path value is parsed using the Stage domain enum. Use the exact enum values defined in the source rather than guessing stage strings.

Employee custom-request reads require `MY_APPRAISAL:VIEW`; submission requires `MY_APPRAISAL:CREATE`. Requests are scoped to the signed-in employee-cycle owner, and Director access is denied. HR review requires `HR_ADMIN` plus `KPI_REQUESTS:VIEW` or `KPI_REQUESTS:APPROVE`. Submission fields are `proposedName`, `description`, `suggestedCategory`, `measurementCriteria`, and `justification`. A decision requires `approve` and a non-blank `comment`; approval additionally requires an active `categoryId`.
10.8 Reports - /api/v1/reports
Method	Endpoint	Purpose
GET	/scores?cycleId={id}	Paged score report for a cycle
GET	/distribution?cycleId={id}	Rating distribution for a cycle
GET	/appraisals/{id}	View appraisal details for authorized reporting users
GET	/scores/export?cycleId={id}	Export score report
10.9 Users - /api/v1/users
Method	Endpoint	Purpose
GET	/roles	List available roles
GET	/	List user accounts
POST	/	Create user account
PUT	/{id}	Update user account
POST	/{id}/reset-password	Administrative password reset
10.10 Notifications - /api/v1/notifications
Method	Endpoint	Purpose
GET	/	List current user's notifications
POST	/{id}/read	Mark notification as read
10.11 Access Control - /api/v1/access-control
All endpoints require the `HR_ADMIN` authority plus the listed `ACCESS_CONTROL` permission. List endpoints accept `q`, `page`, and `size` (capped at 100).
Method	Endpoint	Required permission	Purpose
GET	/roles	VIEW	List roles and assigned employee counts
POST	/roles	CREATE	Create a role
PUT	/roles/{id}	EDIT	Update role name/description
PUT	/roles/{id}/active	EDIT	Activate/deactivate non-system roles
GET	/resources	VIEW	List resources and associated permissions
POST	/resources	CREATE	Register a resource
PUT	/resources/{id}	EDIT	Update resource details
PUT	/resources/{id}/active	EDIT	Activate/deactivate non-system resources
GET	/roles/{roleId}/permissions	VIEW	Read role-resource-permission matrix
PUT	/roles/{roleId}/permissions	EDIT	Transactionally replace active grants
GET	/employees/{employeeId}/roles	VIEW	Read employee role assignments
PUT	/employees/{employeeId}/roles	EDIT	Replace employee role assignments

The Access Control implementation reuses the five RBAC tables created in V6. V24 adds `resource_master.is_system_resource`, marks critical existing roles/resources, and idempotently seeds missing Dashboard/Notifications resources and permissions. V25 adds custom KPI request support and seeds `KPI_REQUESTS:VIEW` and `KPI_REQUESTS:APPROVE` for HR Admin. Role/resource records are deactivated, never physically deleted. `HR_ADMIN` cannot lose its Access Control VIEW/EDIT grants; the last enabled human HR administrator cannot be unassigned. Permission mapping changes lock the role and relevant reference rows in stable order and are audited. User-account administration also requires `HR_ADMIN` in addition to `USER_ADMIN:*`, preventing a custom permission mapping from becoming a role-escalation path. JWT authentication reloads current database authorities on each request, so changes apply without a restart.

10.12 Audit - /api/v1/audit
Method	Endpoint	Purpose
GET	/	Retrieve paged audit history subject to authorization
11. Validation and error handling
Controllers use Jakarta validation annotations for request constraints. Business-rule validation belongs in services so it applies regardless of which client calls the API.

The common exception package includes:
- CodedException: base type for coded application exceptions.
- ResourceNotFoundException: requested resource does not exist or is not available.
- BusinessRuleException: business rule prevents the operation.
- ConflictException: operation conflicts with current state/version.
- TooManyAttemptsException: authentication throttling/attempt limit condition.
- GlobalExceptionHandler: maps application and validation exceptions to API error responses.
- ApiError: common API error representation.
Typical HTTP semantics should be maintained:
Status	Meaning
200	Successful read/update/action with response
201	Resource created, where used by controller
204	Successful action with no response body, where used
400	Invalid request or bean validation failure
401	Missing/invalid authentication
403	Authenticated user lacks permission
404	Resource not found
409	Business/state/version conflict
500	Unexpected server failure
Clients should rely on the API error response/code and HTTP status, not parse internal exception text.
12. Audit logging and application logging
The common audit package contains BaseAuditEntity, AuditLog, AuditEntry, AuditConfig, SystemAuditorContext, AuditHistoryService and AuditHistoryController. These components support recording the actor and timestamps for audited changes and querying history.

Application logging is configured for the PMS package in the development profile. Log meaningful business events such as authentication outcomes, cycle launch/release, reviewer assignment, deadline processing and failed operations. Never log passwords, JWTs, SMTP credentials or sensitive appraisal comments.
13. Notifications and scheduled work
The notification package provides notification listing/read operations and email delivery integration. Email sending is controlled by app.mail.enabled and SMTP configuration. Real email delivery is disabled by default unless MAIL_ENABLED=true and the SMTP settings are supplied.

The appraisal package contains DeadlineJob and deadline-related services. Confirm the scheduling configuration and timezone in SchedulingConfig and TimeConfig when deploying. Production hosts should use a consistent timezone and synchronized system clock.
14. File import/export
Apache POI is used for spreadsheet handling. Reviewer assignment import is a multipart endpoint with the form field named file; reviewer export and score export return downloadable spreadsheet content. The configured maximum multipart file and request size is 2 MB. Validate imported rows server-side and return row-level errors where supported by the service.
15. Running the backend locally
Prerequisites
- JDK 17.
- MySQL server.
- Maven (or the repository Maven Wrapper if present in the checkout).
- Environment variables configured as described above.
PowerShell setup example
Run from the backend project root (the directory containing pom.xml):
$env:SPRING_PROFILES_ACTIVE = "dev"
$env:DB_URL = "jdbc:mysql://localhost:3306/pms?createDatabaseIfNotExist=true"
$env:DB_USER = "your_local_mysql_user"
$env:DB_PASSWORD = "your_local_mysql_password"
$env:JWT_SECRET = "replace-with-a-long-random-local-secret-value"
$env:CORS_ORIGIN = "http://localhost:5173"
$env:MAIL_ENABLED = "false"

mvn spring-boot:run
The backend normally listens on port 8080 unless overridden by runtime configuration. The API base URL is then http://localhost:8080/api/v1.
Build and test commands
mvn clean test
mvn clean verify
mvn spring-boot:run
verify runs the configured JaCoCo report/check lifecycle in addition to the Maven verification phases. The POM configures coverage thresholds; inspect the actual JaCoCo report under target/site/jacoco after a successful verify.
Build executable JAR
mvn clean package
java -jar target/performance-management-system-0.0.1-SNAPSHOT.jar
Set the required environment variables in the process/service environment before starting the JAR.
16. Testing strategy
The project contains JUnit/Spring tests under src/test/java. The intended test layers are:
- Unit tests for services and domain calculations.
- Repository/data tests for persistence behavior.
- Controller tests for request validation and HTTP responses.
- Security tests for roles, ownership and assigned-reviewer access.
- Integration tests for Flyway/schema and application wiring.
High-value business test scenarios include:
1. KPI category/KPI create, update, deactivate and reactivate.
2. Mapping weightages sum to 100 and each mapped category has at least one KPI.
3. Launch blocks invalid mappings or missing reviewers.
4. Launch snapshots KPI/designation information for each included employee.
5. Employees can access only their own appraisals.
6. Reviewers can access only assigned employee-cycle records.
7. L1 cannot submit before self-review; L2 cannot submit before L1; L3 cannot submit before L2.
8. Submitted evaluations cannot be edited except through authorized HR reopen flow.
9. Ratings and required comments are validated and scores are calculated correctly.
10. Deadline job handles complete drafts and incomplete drafts according to the configured policy.
11. Release is blocked until the approved completion rule is satisfied for every eligible employee.
12. Only authorized employees can see released results.
13. Concurrent submissions/updates do not silently overwrite newer versions.
14. Reviewer spreadsheet import rejects invalid or unauthorized assignments.
Do not report tests as passing unless they have been run successfully in the current environment. Record the command, test count, failures and environment used.
17. Production deployment checklist
- [ ] Use a production MySQL database and least-privilege DB account.
- [ ] Set all required environment variables through a secret manager.
- [ ] Replace the development JWT secret with a strong unique secret.
- [ ] Configure HTTPS and production CORS origins.
- [ ] Configure SMTP only if production email is required.
- [ ] Back up the database before Flyway migration.
- [ ] Test all Flyway migrations against a production-like copy.
- [ ] Confirm Hibernate schema validation succeeds.
- [ ] Confirm scheduled jobs use the intended timezone and run only once per logical cluster schedule (if multiple application instances are deployed).
- [ ] Verify role/ownership/assignment checks for every protected endpoint.
- [ ] Verify cycle launch, L1/L2/L3 submission, release and close end to end.
- [ ] Confirm incomplete-cycle release cannot be bypassed if all-stage completion is the approved business rule.
- [ ] Confirm employee results remain hidden until release.
- [ ] Run mvn clean verify and review JaCoCo output.
- [ ] Configure health checks, logs, monitoring and database backups.
- [ ] Ensure secrets, local .env files, database dumps and generated reports are not committed.
18. Known documentation boundaries / items to confirm
This document is based on source inspection, not a running production environment. Before treating it as an operations manual, confirm:
1. Exact role/authority names and endpoint-level authorization annotations in SecurityConfig and controllers.
2. Exact DTO field definitions and example payloads for each API; use the request/response records in the controller and DTO packages as authoritative.
3. The current stage values are `SELF`, `L1`, `L2`, and `L3`. L3 scoring supports `KPI_WISE` and `OVERALL`, with the selected method stored on the L3 evaluation.
4. Reviewer defaults currently use Tech Lead for L1, reporting manager for L2, and manager's manager for L3. This differs from the original requirement's L1 reporting manager and L2 manager's manager; see the root project's `PROJECT_DOCUMENTATION.md`.
5. Exact schema columns, indexes and constraints from all Flyway scripts.
6. Actual test results, JaCoCo percentages and production build status from a fresh run.
7. SMTP provider details, deployment port, database host and production CORS origins.
Primary source locations: pom.xml, src/main/resources/application*.properties, src/main/resources/db/migration, and src/main/java/com/pms/performance_management_system/**