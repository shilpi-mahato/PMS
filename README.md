# Performance Management System

A full-stack appraisal platform for KPI setup, designation mapping, performance cycles, staged reviews, result release, reporting, and audit history.

Employees can also submit custom KPI proposals during goal setting; HR Admin reviews these separately from the existing additional-KPI requests assigned to L1 reviewers.

HR administrators can also manage employee role assignments, roles, application resources, and role-to-permission mappings through the Access Control workspace. Access changes are enforced by backend authorities, not only by frontend navigation.

## Project documentation

- [Full project guide](PROJECT_DOCUMENTATION.md) - architecture, local setup, configuration, workflows, APIs, database, security, and tests.
- [Backend reference](src/README.md) - backend packages, migrations, API route details, and deployment notes.
- [Frontend reference](frontend/README.md) - React architecture, local development, and frontend scripts.
- [Backend test report](BACKEND_TEST_REPORT.md) - recorded backend test and coverage results. Check the report date and environment before relying on its results.

## Quick start

The backend requires Java 17 and a MySQL database. The frontend requires Node.js and npm.

1. Configure the backend environment variables described in [PROJECT_DOCUMENTATION.md](PROJECT_DOCUMENTATION.md#configuration).
2. From the project root, start Spring Boot:

   ```powershell
   .\mvnw.cmd spring-boot:run
   ```

3. In another terminal, enter `frontend`, install its dependencies, and start Vite:

   ```powershell
   cd frontend
   npm.cmd install
   npm.cmd run dev
   ```

4. Open the Vite URL printed in the terminal (normally `http://localhost:5173/`).

Keep the backend terminal running while using the frontend; Vite proxies `/api` requests to the backend.

## Security reminder

Do not commit passwords, tokens, private keys, local environment files, database dumps, or production configuration. The Postman collection should be sanitized to use Postman environment variables before it is shared or committed.
