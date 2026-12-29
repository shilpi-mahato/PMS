# Backend Test Report

## Execution environment

- Execution date: 2026-12-29 (local time, Asia/Kolkata)
- OS: Windows
- Java runtime: Oracle Java 21.0.12.1; the project targets Java 17.
- Maven Wrapper: `mvnw.cmd`, run from the project root.
- Test database: H2 in MySQL mode; Flyway is disabled for the general test profile.
- Project: Spring Boot 4.2.1.

## Test results

Command:

```powershell
.\mvnw.cmd -q verify
```

- Maven result: **BUILD SUCCESS**
- JUnit test methods executed: 361
- Passed: 360
- Failed: 0
- Errors: 0
- Skipped: 1
- Test source files: 68

The skipped test is `com.pms.performance_management_system.common.database.FlywayMigrationIntegrationTest`. It requires `PMS_MIGRATION_TEST_URL` to point to a dedicated empty MySQL database. The V24 migration was not applied to a live MySQL database in this run.

## JaCoCo coverage

JaCoCo 0.8.14 report: `target/site/jacoco/index.html`.

| Metric | Measured | Configured minimum | Result |
|---|---:|---:|---|
| Line coverage | 77.58% | 70% | Passed |
| Branch coverage | 60.58% | 60% | Passed |

Coverage thresholds were not changed.
