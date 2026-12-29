# PMS Project Documentation

This guide describes the backend and frontend currently present in this repository. Source code, controller DTOs, and Flyway migrations remain the authoritative details for API fields and database constraints. This is not a claim that the project has been deployed or tested against a production environment.

## Contents

1. [Overview and scope](#overview-and-scope)
2. [Technology and repository layout](#technology-and-repository-layout)
3. [Local development setup](#local-development-setup)
4. [Configuration](#configuration)
5. [Roles and application areas](#roles-and-application-areas)
6. [Business workflows](#business-workflows)
7. [API overview](#api-overview)
8. [Data and migrations](#data-and-migrations)
9. [Security, audit, and notifications](#security-audit-and-notifications)
10. [Tests and quality checks](#tests-and-quality-checks)
11. [Known implementation notes](#known-implementation-notes)

## Overview and scope

PMS is a web application for setting employee KPIs, running dated appraisal cycles, collecting self and reviewer evaluations, and releasing results. HR configures the KPI library and mappings, creates cycles, manages reviewer assignments and deadlines, and reviews reports. Employees and assigned reviewers work through the stages permitted to them.

The current application includes:

- Department KPI categories and KPIs, including activation/deactivation.
- KPI mapping to employee designations, with category weightage validation.
- Employee and user administration.
- Access Control management for employee role assignments, roles, resources, and permission mappings.
- Cycle creation, launch preview, launch, progress, deadline extension, reopen, release, and close.
- Self review and sequential L1, L2, and L3 evaluations.
- Optional additional KPI requests and reviewer decisions.
- Separate employee custom KPI proposals with an HR Admin review queue.
- KPI-wise and overall scoring choices for L3.
- In-app notifications, optional email delivery, reports, Excel import/export, and audit history.

Salary changes, promotions, peer/360-degree feedback, and mobile applications are outside the stated PMS scope.

## Technology and repository layout

| Area | Technology |
|---|---|
| Backend | Java 17, Spring Boot 4.2.1, Spring WebMVC |
| Persistence | Spring Data JPA/Hibernate and JDBC helpers |
| Database/schema | MySQL and Flyway |
| Authentication | Spring Security, JWT bearer tokens, BCrypt password encoding |
| Frontend | React 19, TypeScript, React Router hash routing, Vite |
| UI/data visualization | Tailwind CSS, HeroUI, Recharts |
| Excel | Apache POI |
| Tests | JUnit 5, Mockito, Spring test support, H2, Vitest, Testing Library |
| Coverage | JaCoCo |

Important directories:

```text
.
|-- pom.xml                         Spring Boot build and backend dependencies
|-- mvnw.cmd                        Maven Wrapper for Windows
|-- src/
|   |-- main/java/...               Backend features and shared services
|   |-- main/resources/
|   |   |-- application*.properties Runtime configuration
|   |   `-- db/migration/           Ordered Flyway migrations
|   `-- test/                       Backend tests and test configuration
|-- frontend/
|   |-- src/pages/                  Feature pages
|   |-- src/services/               API clients
|   |-- src/types/                  Frontend request/response types
|   `-- package.json                Frontend scripts and dependencies
|-- src/PMI_postman_collection.json Postman API collection
|-- src/README.md                   Backend-focused documentation
`-- frontend/README.md              Frontend-focused documentation
```

Backend feature packages are organized around authentication, users, employees, departments, designations, KPI management, cycles, appraisal workflows, notifications, and shared security/audit/configuration. Controllers expose HTTP APIs; services implement workflow rules and transactions; repositories and the shared JDBC layer access data; DTOs define API payloads.

## Local development setup

### Prerequisites

- Java 17.
- MySQL with a database available for PMS.
- Node.js and npm.
- PowerShell on Windows (commands below use Windows conventions).

### Configure and start the backend

The application uses Flyway to apply schema migrations at startup. Hibernate validates the schema; it does not create or update it automatically.

Set local environment values in a PowerShell terminal. Replace the sample placeholders with your own local configuration; do not commit real passwords or JWT secrets:

```powershell
$env:DB_URL = "jdbc:mysql://localhost:3306/pms?createDatabaseIfNotExist=true"
$env:DB_USER = "<your-local-mysql-user>"
$env:DB_PASSWORD = "<your-local-mysql-password>"
$env:JWT_SECRET = "<a-private-random-secret-at-least-32-characters>"
$env:CORS_ORIGIN = "http://localhost:5173"
$env:SPRING_PROFILES_ACTIVE = "dev"
.\mvnw.cmd spring-boot:run
```

If the Maven Wrapper cannot start in your environment, use an installed Maven version:

```powershell
mvn spring-boot:run
```

The backend normally listens on `http://localhost:8080`. The `dev` profile enables the development seeder. It creates local sample users only when the database has no human accounts; it is not a production provisioning mechanism.

### Configure and start the frontend

In another terminal:

```powershell
cd frontend
Copy-Item .env.example .env.local
npm.cmd install
npm.cmd run dev
```

Vite normally serves the UI at `http://localhost:5173/`. The app uses hash routes, so pages appear as URLs such as `http://localhost:5173/#/overview`. Vite proxies `/api` to `http://localhost:8080` by default.

If the backend uses another local URL, change `VITE_PROXY_TARGET` in `.env.local`. For deployments without the Vite proxy, configure `VITE_API_URL` to the backend API base (normally `/api/v1` on the same origin or an absolute API URL).

Keep both processes running while using the UI. A Vite proxy `ECONNREFUSED` usually means the backend is not listening at the proxy target.

## Configuration

Shared runtime properties are in `src/main/resources/application.properties`; environment variables supply local/deployment-specific values.

| Variable/property | Purpose |
|---|---|
| `DB_URL` | MySQL JDBC URL |
| `DB_USER`, `DB_PASSWORD` | Database credentials |
| `JWT_SECRET` | Private HS256 signing secret; configuration requires at least 32 characters |
| `CORS_ORIGIN` | Allowed frontend origin |
| `MAIL_ENABLED` | Enables email queue delivery; defaults to `false` |
| `MAIL_FROM` | Email sender address |
| `SPRING_MAIL_HOST`, `SPRING_MAIL_PORT` | SMTP host and port |
| `SPRING_MAIL_USERNAME`, `SPRING_MAIL_PASSWORD` | SMTP credentials when required |
| `SPRING_PROFILES_ACTIVE` | Active Spring profile; use `prod` on Railway for production-only initialization |
| `PMS_BOOTSTRAP_ADMIN_USERNAME`, `PMS_BOOTSTRAP_ADMIN_PASSWORD` | One-time first production administrator credentials |
| `PMS_BOOTSTRAP_ADMIN_EMPLOYEE_CODE` | Employee code for the required HR administrator employee record |
| `PMS_BOOTSTRAP_ADMIN_FIRST_NAME`, `PMS_BOOTSTRAP_ADMIN_LAST_NAME` | Name for that employee record |
| `PMS_BOOTSTRAP_ADMIN_EMAIL` | Email for that employee record |
| `VITE_API_URL` | Frontend API base URL |
| `VITE_PROXY_TARGET` | Backend target used by Vite's `/api` proxy |

Email messages are queued in the database. Real delivery requires `MAIL_ENABLED=true` and working SMTP configuration. Keep secrets in environment variables or a secret manager, not in source-controlled properties or Postman files.

There is no checked-in `application-prod.properties`; Railway should set `SPRING_PROFILES_ACTIVE=prod`. The prod-only first-admin initializer needs the `PMS_BOOTSTRAP_ADMIN_*` values only when no enabled human account with the `HR_ADMIN` role exists. It validates settings before writes, then takes an InnoDB row lock on the unique `HR_ADMIN` role row with `SELECT ... FOR UPDATE`, rechecks for an admin, and creates the employee, user, and role mapping in one transaction. This serializes simultaneous Railway replicas without relying on `SYSTEM_JOB`. It creates the HR employee record required by the schema, uses the seeded HR department and `HR_MANAGER` designation, and marks the employee exempt from appraisal. The initial password must be at least 12 characters and no more than 72 UTF-8 bytes. The new account must change its password at first login. After confirming the account works, remove the bootstrap password variable from Railway; subsequent restarts are no-ops while an enabled HR administrator remains.

The Database has no `ADMIN` account type. Human sign-in accounts use `account_type=HUMAN`; administrator access is granted through the `HR_ADMIN` role in `employee_role_mapping`.

## Roles and application areas

Access is controlled by backend authorities and record ownership/assignment checks. Hiding a link in the UI is not a security boundary.

| Actor | Main capabilities |
|---|---|
| HR/admin users | KPI library and mappings, employees/users (as authorized), cycle management, reviewer assignment, progress, deadlines, reopen, release, reports, audit |
| Employee | Own appraisal, self-review, additional KPI request, released result |
| Assigned reviewer | Reviews assigned employees at the active stage; eligible reviewers can decide additional KPI requests |
| Director / CEO | Is not an appraisal subject; may review only at L3. “My appraisals” is hidden and blocked by the backend. |

Frontend areas include Dashboard, My appraisals, My reviews, Performance cycles, KPI library, Designation mapping, Reports, Employees, Users, Notifications, Audit history, and HR-only Access Control. Available navigation depends on the signed-in user's authorities.

The seeded company roles are `HR_ADMIN` and `EMPLOYEE`. L1/L2/L3 are appraisal stages and reviewer assignments, not permanent RBAC roles. The Access Control screen reuses `role_master`, `resource_master`, `permission_master`, `role_resource_permission`, and `employee_role_mapping`; no parallel authorization tables are created. HR management routes require both the `HR_ADMIN` authority and the corresponding `ACCESS_CONTROL:VIEW`, `CREATE`, or `EDIT` permission.

## Business workflows

### KPI library and designation mapping

HR maintains a department-scoped hierarchy of KPI categories and KPIs. Entries can be deactivated/reactivated rather than physically removed where historical use must be preserved. Designation mappings select applicable categories and KPIs and set category weightages. The service validates that category weightages total exactly 100%, and that mapped categories have active KPIs before launch.

At launch, PMS copies the mapped KPI names, descriptions, target notes, and weightages into employee-cycle KPI snapshots. Later edits to the master library or mapping do not rewrite those snapshots.

An employee may request an additional active KPI from their department's library during goal setting. The assigned L1 reviewer approves or rejects the request with a comment. A KPI in a category outside the designation mapping can have zero snapshot weight; the additional KPI therefore may not contribute to the weighted score unless its category has mapped weight.

Custom KPI proposals are a separate workflow and do not replace or change the existing additional-KPI request process. During goal setting, an employee can submit multiple distinct proposals for the current appraisal cycle and view their statuses and HR comments. Duplicate pending proposals with substantially identical names are blocked for the same employee-cycle. HR Admin reviews proposals in the KPI Library queue and must select an active category in the employee's department before approval. Approval reuses an equivalent KPI in that category or creates one, then adds it only to the requesting employee's current `employee_cycle_kpi` snapshot in a transaction. It does not map the KPI to other employees or designations. Rejection retains the comment and review history. Nightly expiry applies only to the existing-KPI/L1 workflow, not custom proposals.

### Cycle setup and launch

Cycle status follows:

```text
DRAFT -> LAUNCHED -> RELEASED -> CLOSED
```

The schedule includes the review period, goal-setting end, self-review end, L1 end, L2 end, and L3 end dates. Goal setting, Self, L1, L2, and L3 deadlines must be strictly ordered. Cycles cannot overlap review periods. HR can preview inclusion, skipped employees, reviewer issues, and mapping errors before launching.

Launch validates eligibility and reviewer/mapping requirements, snapshots the applicable data, creates employee-cycle records, queues launch notifications, and records the cycle action. Employees who joined less than 90 days before the review period ends are listed as skipped. Inactive employees are removed from running cycles by housekeeping while their records remain available for audit.

Employees with the `DIRECTOR` designation (the CEO) are excluded as appraisal subjects. The CEO cannot be assigned as an L1 or L2 reviewer and is eligible only for L3. Existing historical employee-cycle data is not deleted or rewritten by this rule.

### Review sequence, editability, and scoring

Employee progress follows:

```text
NOT_STARTED -> SELF_SUBMITTED -> L1_SUBMITTED -> L2_SUBMITTED
            -> L3_SUBMITTED -> RELEASED
```

Only the current stage can be edited. Self-review remains unavailable until goal setting has closed. L1 waits for Self, L2 waits for L1, and L3 waits for L2. Submitted evaluations are read-only unless HR reopens the stage with a reason and a new due date.

KPI-wise scoring averages KPI ratings within each category, multiplies by the category's weightage, sums the category contributions, and rounds to two decimal places. Ratings are whole numbers from 1 to 5. Manual KPI-wise submissions require ratings and qualifying comments for each KPI.

L3 additionally supports:

- `KPI_WISE` (default): rate every KPI and calculate the weighted score.
- `OVERALL`: enter one whole-number score from 1 to 5 and an overall comment.

The selected L3 method is stored on the L3 evaluation. The frontend warns before clearing entries when switching methods.

### Deadlines, notifications, and release

The scheduled deadline job runs using the Asia/Kolkata timezone (default cron: 00:15 daily). It performs housekeeping, handles overdue drafts, and sends reminders to the currently pending reviewer three days and one day before a deadline. Complete drafts can be auto-submitted under the job's validation rules; incomplete drafts are marked `MISSED` and reported to HR.

Deadline extensions are forward-only. HR can reopen a stage with a reason and due date. Important actions are audit logged. Email delivery is optional and disabled by default; in-app notifications are stored independently of SMTP delivery.

HR release is strict: **every eligible employee must have submitted Self, L1, L2, and L3 evaluations with valid 1-5 scores**. The final rating must be finalized and match the L3 score. An incomplete or missed review blocks release; the API returns a conflict with pending-stage details. Employee results become visible after release. Closing a released cycle makes it read-only.

## API overview

Base URL: `http://localhost:8080/api/v1`. Login is public; protected APIs use a bearer token. Exact DTO fields, validation, paging parameters, and authorities are defined in the controller and DTO source.

| Area | Main routes |
|---|---|
| Authentication | `/auth/login`, `/auth/me`, `/auth/logout`, `/auth/change-password` |
| KPI library | `/departments`, `/departments/{id}/categories`, `/categories/{id}`, `/categories/{id}/kpis`, `/kpis/{id}` |
| Designations | `/designations`, `/designations/{designationId}/kpi-mapping` |
| Employees | `/employees` |
| Cycles | `/cycles` |
| Cycle operations | `/cycles/{id}/launch-preview`, `/cycles/{id}/launch`, `/cycles/{id}/reviewers`, `/cycles/{id}/progress`, `/cycles/{id}/extend`, `/cycles/{id}/release`, `/cycles/{id}/close`, `/employee-cycles/{id}/reopen` |
| Self appraisal | `/my/appraisals`, `/my/appraisals/{id}/draft`, `/my/appraisals/{id}/submit`, `/my/appraisals/{id}/kpi-options`, `/my/appraisals/{id}/kpi-requests`, `/my/appraisals/{id}/custom-kpi-categories`, `/my/appraisals/{id}/custom-kpi-requests` |
| Reviews | `/reviews/pending`, `/reviews/{id}/{stage}`, `/reviews/{id}/{stage}/draft`, `/reviews/{id}/{stage}/submit`, `/reviews/kpi-requests` |
| Custom KPI review | `/kpi-requests/custom`, `/kpi-requests/custom/{requestId}/decision` |
| Reports | `/reports/scores`, `/reports/distribution`, `/reports/appraisals/{id}`, `/reports/scores/export` |
| Notifications | `/notifications`, `/notifications/{id}/read` |
| User administration | `/users`, `/users/roles`, `/users/{id}`, `/users/{id}/reset-password` |
| Access Control | `/access-control/roles`, `/access-control/resources`, `/access-control/roles/{roleId}/permissions`, `/access-control/employees/{employeeId}/roles` |
| Audit | `/audit` |

### Access Control API

All endpoints below are restricted to authenticated `HR_ADMIN` users with the matching `ACCESS_CONTROL` permission. List endpoints accept `q`, `page`, and `size` (maximum size 100). Creates return HTTP 201; successful updates return HTTP 200. Validation, duplicate records, missing IDs, and business safeguards use the centralized API error response.

| Method | Endpoint | Required access | Purpose |
|---|---|---|---|
| GET | `/access-control/roles` | `ACCESS_CONTROL:VIEW` | Search/paginate roles and show active employee counts |
| POST | `/access-control/roles` | `ACCESS_CONTROL:CREATE` | Create a role with a unique code and name |
| PUT | `/access-control/roles/{id}` | `ACCESS_CONTROL:EDIT` | Update a role name and description |
| PUT | `/access-control/roles/{id}/active` | `ACCESS_CONTROL:EDIT` | Activate/deactivate a non-system role |
| GET | `/access-control/resources` | `ACCESS_CONTROL:VIEW` | Search/paginate resources and show associated permissions |
| POST | `/access-control/resources` | `ACCESS_CONTROL:CREATE` | Register a resource with a unique code, name, and route |
| PUT | `/access-control/resources/{id}` | `ACCESS_CONTROL:EDIT` | Update resource details |
| PUT | `/access-control/resources/{id}/active` | `ACCESS_CONTROL:EDIT` | Activate/deactivate a non-system resource |
| GET | `/access-control/roles/{roleId}/permissions` | `ACCESS_CONTROL:VIEW` | Read a role's resource/permission matrix |
| PUT | `/access-control/roles/{roleId}/permissions` | `ACCESS_CONTROL:EDIT` | Replace a role's active permission grants transactionally |
| GET | `/access-control/employees/{employeeId}/roles` | `ACCESS_CONTROL:VIEW` | Read employee role assignments |
| PUT | `/access-control/employees/{employeeId}/roles` | `ACCESS_CONTROL:EDIT` | Replace employee role assignments |

Permission updates lock the role row and referenced resource/permission rows in stable ID order. Employee role updates lock the employee and linked account, and the HR administrator role lock protects the last-enabled-admin invariant. The service rejects duplicate mappings, unknown/inactive grants, and removal of the final enabled human `HR_ADMIN`. System-critical roles/resources cannot be deactivated; records are never physically deleted. Mutations are audit logged.

### Custom KPI request API

Employee endpoints are scoped to the signed-in employee-cycle owner and require `MY_APPRAISAL:VIEW` for reads or `MY_APPRAISAL:CREATE` for submissions. The Director is denied these employee endpoints. HR endpoints require both `HR_ADMIN` and the seeded `KPI_REQUESTS:VIEW` or `KPI_REQUESTS:APPROVE` permission.

| Method | Endpoint | Required access | Purpose |
|---|---|---|---|
| GET | `/my/appraisals/{employeeCycleId}/custom-kpi-categories` | `MY_APPRAISAL:VIEW` | List active categories available to the employee's department |
| GET | `/my/appraisals/{employeeCycleId}/custom-kpi-requests` | `MY_APPRAISAL:VIEW` | View the employee's own custom request history and review comments |
| POST | `/my/appraisals/{employeeCycleId}/custom-kpi-requests` | `MY_APPRAISAL:CREATE` | Submit a proposal (`proposedName`, `description`, `suggestedCategory`, `measurementCriteria`, `justification`) during goal setting |
| GET | `/kpi-requests/custom` | `HR_ADMIN` + `KPI_REQUESTS:VIEW` | List pending custom proposals with active department categories |
| POST | `/kpi-requests/custom/{requestId}/decision` | `HR_ADMIN` + `KPI_REQUESTS:APPROVE` | Approve/reject with a required comment; approval also requires an active `categoryId` |

Decision payload: `{"approve": true, "categoryId": 4, "comment": "Reviewed"}` for approval; rejection uses `approve: false`, may omit `categoryId`, and still requires a comment. The custom-request permission is added idempotently by Flyway V25 for the existing HR Admin role. These APIs use the existing `kpi_request` table and audit/notification services; custom requests are distinguished by `request_type='CUSTOM'`.

Reviewer import/export uses the cycle reviewer routes; imports accept a multipart file. Check controller DTOs for required columns and accepted formats.

### Postman

The Postman collection is at `src/PMI_postman_collection.json`. **Before sharing or committing it, replace hardcoded password values with Postman environment variables** and ensure no environment contains real credentials or tokens.

## Data and migrations

Flyway migrations live in `src/main/resources/db/migration` and are applied in version order. Current source contains migrations V1 through V25, covering master data, KPI setup, cycles, evaluations, RBAC, L3, audit/workflow support, accounts, login attempts, additional KPI scoring, and custom KPI requests. V24 adds the system-resource safeguard and completes Dashboard/Notifications RBAC reference data. V25 extends the existing `kpi_request` schema with proposal fields and request type, preserves existing records as `EXISTING`, allows pending custom requests without a master KPI ID, and adds the custom request queue indexes and HR permissions. Never edit a migration that has already been applied to a shared database; add a new versioned migration for schema changes.

Major logical data groups:

- Department, designation, employee, application user, role, and permission.
- KPI category, KPI, designation category/KPI mappings.
- Performance cycle, employee-cycle assignments, reviewer overrides, and skipped employees.
- Employee-cycle KPI snapshots, extra KPI requests, evaluations, and per-KPI ratings/comments.
- Notifications/email delivery records, audit records, revoked tokens, and login-attempt tracking.

The precise schema—including foreign keys, checks, indexes, and audit fields—is defined by the migration SQL. Back up important data and test migrations against a copy before production rollout.

## Security, audit, and notifications

- JWT bearer authentication is stateless; the signing secret and CORS origin are externalized.
- JWT authentication reloads current role and permission authorities from the database, so role/resource permission changes are reflected on subsequent requests without an application restart.
- Access Control APIs require `HR_ADMIN` plus the corresponding `ACCESS_CONTROL:*` permission; frontend route guards are supplemental only.
- Custom KPI review APIs require `HR_ADMIN` plus the corresponding `KPI_REQUESTS:*` permission; employee request reads and writes also enforce cycle ownership in the service.
- Notification list/read APIs enforce `NOTIFICATIONS:VIEW` and `NOTIFICATIONS:EDIT` and remain scoped to the signed-in user's own inbox.
- BCrypt is used for password encoding.
- Controllers apply authority checks; services check ownership and reviewer assignment.
- Logout revokes the token; password-change and administrative reset flows are supported.
- Bootstrap accounts are marked for a required password change. The login token is restricted to password-change-related endpoints; the frontend hides workspace navigation and requires the password-change form until the change succeeds.
- Audit entries capture important create/update/submit/reopen/release operations and their actors.
- Notifications are stored in-app. Email delivery is processed from a queue with retries when enabled.
- Avoid logging credentials, tokens, or sensitive appraisal comments.
- The development seed and any credentials it creates are local-only. Change sample credentials and never reuse them in production.

## Tests and quality checks

Backend commands from the project root:

```powershell
.\mvnw.cmd clean test
.\mvnw.cmd verify
```

`verify` generates the JaCoCo report and enforces the thresholds configured in `pom.xml` (70% line coverage and 60% branch coverage). Reports are under `target/site/jacoco/`. The migration integration test may require a dedicated MySQL URL; see its test configuration before running it.

Frontend commands from `frontend`:

```powershell
npm.cmd test
npm.cmd run lint
npm.cmd run build
npm.cmd run format:check
```

Use the checked-in [backend test report](BACKEND_TEST_REPORT.md) for recorded results, but verify its execution date and environment; it is not a substitute for running tests after new changes.

## Known implementation notes

1. **Reviewer default discrepancy:** The current `LaunchService` and draft reviewer list in `ReviewerService` default L1 from `employee.tech_lead_id`, L2 from `employee.manager_id`, and L3 from the manager's `manager_id`. The original PMS statement instead specifies L1 as the reporting manager and L2 as that manager's manager. HR overrides exist, but this default mismatch remains a known implementation issue until the reviewer relationship is updated.
2. **L3 extends the original flow:** L3 is an additional stage; it is currently required for release and determines the final rating.
3. **Email is configuration-dependent:** SMTP delivery is off unless explicitly enabled and configured.
4. **Postman credentials:** The collection has hardcoded password fields; sanitize them before publishing the collection.

For code-specific details, see [backend documentation](src/README.md) and [frontend documentation](frontend/README.md).
