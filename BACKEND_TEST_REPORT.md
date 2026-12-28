# Backend Test Report

## Execution environment

- Execution date: 2026-12-28 (local time, Asia/Kolkata)
- OS: Windows 11
- Java runtime: Oracle Java 21.0.12.1
- Maven wrapper: `mvnw.cmd` is present and configured for Maven 3.10.2.
- Wrapper execution: blocked because its PowerShell bootstrap is incompatible with the current constrained-language PowerShell environment (`Cannot invoke method...` / `Cannot start maven from wrapper`).
- Maven fallback: cached Maven 3.10.1 distribution at `C:\Users\ShilpiMahato\.m2\wrapper\dists\apache-maven-3.10.1\...`
- Project targets Java 17 and Spring Boot 4.2.1.
- Test database configuration: H2 in MySQL mode, with Flyway disabled by default; the dedicated MySQL migration test requires a separate environment variable.

No production or test source files were changed for this test-only validation task. This report is the only file created.

## Test inventory

- Test classes discovered: 63
- JUnit `@Test` methods: 276
- Maven test suites executed: 63

## `clean test` result

The requested `.\mvnw.cmd clean test` command was attempted and could not start Maven due to the wrapper/PowerShell limitation above. The full suite was then run with the cached Maven fallback:

```text
mvn.cmd clean test
```

- Maven test result: **BUILD SUCCESS**
- Tests executed: 276
- Passed: 275
- Failed: 0
- Errors: 0
- Skipped: 1
- Test execution time: approximately 64 seconds
- Compilation errors: none

### Skipped test

- Class: `com.pms.performance_management_system.common.database.FlywayMigrationIntegrationTest`
- Method: its migration integration test
- Exact skip reason: `Assumption failed: Set PMS_MIGRATION_TEST_URL to an empty dedicated MySQL test database to run migration coverage`
- This database-backed migration check was skipped by its environment assumption; it is not counted as passed.

There were no failed tests, so there are no failed-test messages or test root causes to report.

## JaCoCo coverage

JaCoCo 0.8.14 is configured in `pom.xml`. The `verify` lifecycle generated the report at `target/site/jacoco/index.html` and the CSV at `target/site/jacoco/jacoco.csv`.

| Metric | Measured | Configured minimum | Result |
|---|---:|---:|---|
| Line coverage | 22.25% | 70% | Below threshold |
| Branch coverage | 54.38% | 60% | Below threshold |

## `verify` result

The requested `.\mvnw.cmd verify` command was attempted and was blocked by the same wrapper/PowerShell limitation. The cached Maven fallback was run:

```text
mvn.cmd verify
```

- Maven verify result: **BUILD FAILURE**
- Test execution during verify: 276 tests; 0 failed; 0 errors; 1 skipped.
- Root cause: JaCoCo coverage check failed. Maven reported: `branches covered ratio is 0.53, but expected minimum is 0.60`.
- The measured line coverage is also below the configured 70% minimum. The verify output specifically reported the branch threshold violation.
- No thresholds were changed.

## Overall conclusion

The tests that executed passed, but the complete suite had one environment-skipped migration test. The `clean test` lifecycle succeeded. The final `verify` lifecycle **did not pass** because coverage thresholds were not met; the suite should not be reported as a successful verify.
