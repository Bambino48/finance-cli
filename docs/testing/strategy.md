# Initial test strategy

## Test layers

- Unit tests for value objects, entities and domain services.
- Property-based tests for mathematical and conservation invariants.
- Application tests for use-case orchestration and failure atomicity.
- PostgreSQL integration tests for native types, constraints, transaction boundaries and concurrency.
- End-to-end tests for CLI behavior, output and exit codes.
- Security regression tests for injection, path and resource-boundary controls.

## Financial test priorities

- Zero, negative and extremely large amounts.
- Currency fraction digits, especially XOF.
- Incompatible currencies and explicit rounding.
- Insufficient funds and failed persistence.
- Same-currency transfer conservation.
- Date boundaries and leap years.
- Duplicate and recurring operations.
- Backup integrity and restore equivalence.

## FINANCE-QG-001 proposal

- Instruction and line coverage: at least 95%.
- Branch coverage: at least 90%.
- Failed automated tests: zero.
- Compilation and blocking format violations: zero.
- Untreated critical static-analysis, vulnerability or secret findings: zero.

Checks will be enabled progressively. Once enabled, missing or invalid mandatory reports fail the gate. Coverage is evidence, not a substitute for behavioral assertions.

## Current activation state

- Compilation, tests, Spotless and Checkstyle are blocking during `verify`.
- JaCoCo execution and reporting are active.
- Coverage thresholds are blocking now that the `Money` production value object exists: instruction and line coverage must reach 95%, and branch coverage 90%.
- Monetary algebra properties use deterministic generated inputs with a documented seed until a dedicated engine is compatible with JUnit Platform 6 and automation requirements.
- Vulnerability, mutation and SBOM gates remain planned and must not be reported as active.
- The opt-in Maven `integration` profile runs `*IT` tests against an isolated PostgreSQL service. It requires explicit `FINANCECLI_IT_JDBC_URL`, `FINANCECLI_IT_USERNAME` and `FINANCECLI_IT_PASSWORD` environment variables and never defaults to a developer or production database.
- Run `./mvnw clean verify -Pintegration` (or `mvnw.cmd clean verify -Pintegration` on Windows) with a fresh disposable database on loopback. Give the restricted test role ownership of the `financecli` schema so Flyway can apply V001.
- The integration profile builds the executable `-cli.jar` before Failsafe launches it in separate Java processes. The workflow verifies account and category creation, income, expenses, transfers, persisted balances, sorted and filtered history, rejected writes and the stdout/stderr contract.
