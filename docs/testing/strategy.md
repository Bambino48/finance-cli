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
- PIT mutation testing runs with the opt-in `mutation` profile. The initial score is a baseline. Automated vulnerability gating remains planned.
- The opt-in Maven `integration` profile runs `*IT` tests against an isolated PostgreSQL service. It requires explicit `FINANCECLI_IT_JDBC_URL`, `FINANCECLI_IT_USERNAME` and `FINANCECLI_IT_PASSWORD` environment variables and never defaults to a developer or production database.
- Run `./mvnw clean verify -Pintegration` (or `mvnw.cmd clean verify -Pintegration` on Windows) with a fresh disposable database on loopback. Give a role without superuser, database-creation or role-creation privileges ownership of the disposable database or of a precreated `financecli` schema so Flyway can apply the migrations. Set `currentSchema=financecli` in the test JDBC URL so direct JDBC assertions use the same schema as the CLI.
- The integration profile builds the executable `-cli.jar` before Failsafe launches it in separate Java processes. The workflow verifies account and category creation, income, expenses, transfers, persisted balances, sorted and filtered history, rejected writes and the stdout/stderr contract.
- For the encrypted-backup and restore scenarios, set `FINANCECLI_IT_GPG` and `FINANCECLI_IT_PG_DUMP` to the local executable paths. Keep `pg_restore` beside `pg_dump`, and set `FINANCECLI_IT_RESTORE_DB` to a separate empty database on the same service, writable by the restricted test role. Use only synthetic data and disposable keys.
- `DistributionLicensesIT` checks that the distribution ZIP includes the rebuilt executable JAR and that its embedded pgJDBC license files match the upstream archive byte for byte.

## Deterministic property suite

Run `./mvnw -Dtest=*PropertiesTest test` or `mvnw.cmd "-Dtest=*PropertiesTest" test`.
The usual `verify` lifecycle also runs these tests. All values are synthetic and
the assertions run without PostgreSQL.

| Property group | Generated cases | Invariants |
| --- | ---: | --- |
| Money | 90,000 | Addition/subtraction, commutativity and negation in XOF, EUR and KWD, covering scales 0, 2 and 3. |
| Account and transaction balance | 20,000 | Equal credit/debit and equal income/expense restore the starting account. |
| Transfers | 13,000 | Same-currency asset conservation. Cross-currency transfer effects, quote retention, target precision and half-even rounding. |
| Posting balance | 2,000 | Exact per-currency totals after splitting and shuffling. Equal numeric amounts in different currencies cannot cancel. |

The seeds live in the test sources. The money, FX rounding and posting-balance
assertions report the seed and sample index on failure. The generator loops
do not perform automatic shrinking. jqwik 1.10.2 remains on the JUnit Platform
1.x line, so these tests retain the project's deterministic JUnit implementation.
[Upstream release notes](https://jqwik.net/release-notes.html)

## Mutation testing

Run `./mvnw -Pmutation verify` or `mvnw.cmd "-Pmutation" verify`.
PIT mutates the domain and application packages and runs tests from those
packages, including the deterministic property suite. This scope runs without
PostgreSQL or GnuPG. The regular Maven verification checks still apply.
PIT fails if it generates no mutants. The HTML index and XML details are written
to `target/pit-reports/` for local review.

Use survived and uncovered mutants to prioritize missing assertions. Review
surviving mutations for behavioral equivalence before treating them as test gaps.
See the [PIT Maven options](https://pitest.org/quickstart/maven/).

The initial run generated 279 mutants. Tests killed 250, 14 survived, and 15
had no coverage. PIT reported a 90% mutation score and 95% test strength.
`SearchTransactionsQuery` accounted for 7 survivors and 11 uncovered mutants,
including amount validation and range/filter conditions. Use the XML report to
review these cases alongside the CLI and persistence tests before changing behavior.

For the opt-in CLI latency benchmark and synthetic PostgreSQL fixture,
see the [performance baseline](performance-baseline.md).

## FINANCE-QG-001 evidence profile

Run `./mvnw -Pquality clean verify` or `mvnw.cmd "-Pquality" clean verify`
for an isolated baseline run. Use the build-directory property to keep earlier
reports, for example `-Dfinancecli.build.directory=target/quality-run` with a
fresh directory. The base Maven lifecycle enforces Java and Maven versions,
dependency convergence, compilation, Surefire, JaCoCo, Spotless and Checkstyle.

The quality profile additionally checks that mandatory XML reports are current
and parseable, that unit tests actually ran, and that the coverage report
contains instruction, line and branch counters meeting 95%, 95% and 90%.
The Checkstyle report must contain inspected source files and zero violations.
Missing, stale and malformed reports fail verification. The report validator
runs using Maven's JDK with the build-only Exec Maven plugin 3.8.0.

Combine `quality` with `integration` or `mutation` to require the corresponding
Failsafe or PIT evidence. The integration profile still requires a disposable
PostgreSQL setup when selecting the live database suite. The distribution-only
check can be selected via `-Dit.test=DistributionLicensesIT`. PIT must produce
a nonempty report of completed mutation outcomes. Its score is tracked as a
baseline pending a separately validated threshold.

Dependency and secret checks remain separate from the automated Maven gate.
Activity 112 rechecked 27 application, test and embedded library coordinates
from the recorded inventory plus the Exec Maven plugin. OSV returned the same
two embedded SCRAM matches covered by the installed pgJDBC driver fix.
A working-tree scan for common private-key and credential patterns had no
matches. These checks cover the queried coordinates and patterns. See the
[dependency review](../security/dependency-review.md) and
[Exec Maven plugin metadata](https://www.mojohaus.org/exec-maven-plugin/summary.html).

The activity 112 run used a fresh build directory. The first run stopped at the
line coverage threshold. An added regression test verifies journal output for
income and reversal of a cross-currency transfer. The final run passed 352 unit
tests, the distribution license test and the quality evidence check. JaCoCo
reported 96.41% instruction, 95.75% line and 91.07% branch coverage. PIT killed
250 of 279 mutants. Tested rejection cases included missing, malformed and stale
reports, below-threshold coverage, zero executed tests and missing optional
profile evidence.

## Software bill of materials

Run `mvnw.cmd "-Psbom,quality" verify` to generate CycloneDX 1.6
`bom.json` and `bom.xml` in the Maven build directory. The profile uses the
pinned CycloneDX Maven plugin 2.9.3. The inventory covers the compile and
runtime Maven graph. Components embedded inside dependency JARs, build
plugins and host software are outside this inventory. See the
[dependency review](../security/dependency-review.md) for the four components
embedded by pgJDBC. [CycloneDX Maven plugin](https://cyclonedx.github.io/cyclonedx-maven-plugin/)

## Reproducible build verification

On Windows, run `./scripts/verify-reproducible-build.ps1` from PowerShell.
The script runs Maven Wrapper with the quality and SBOM profiles twice.
Each execution uses a fresh build directory under `target/reproducibility-*`.
The Maven output timestamp is pinned in the POM. Compare the standard JAR,
executable JAR, both distribution archives and both CycloneDX files. The script writes
both sets of SHA-256 values to `sha256-comparison.csv` and fails on a difference.

Use the same source checkout, JDK and resolved Maven dependencies for both
runs. This procedure verifies independent build outputs in one environment.
[Apache Maven reproducible builds](https://maven.apache.org/guides/mini/guide-reproducible-builds.html)
