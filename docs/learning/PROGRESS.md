# FinanceCLI progress journal

## Current state

| Field | Value |
|---|---|
| Current version | Version 6 — Industrialization and professional distribution |
| Current phase | Architecture and distribution |
| Current activity | Activity 120 — v0.4.0 published and verified |
| Current branch | `main` |
| Validated activities | Activities 01–07, 11–34 and 36–120 |
| Completed activities | 01–07, 11–34 and 36–120, excluding publication for activity 55 |
| Global reference progress | 116/120 |
| Available features | Executable CLI, PostgreSQL persistence, account and category management, income, expenses, transfers and transaction history |

## Completed work

- Audited the Windows, PowerShell, Java, Maven, Git and GitHub CLI environment.
- Confirmed the masterclass directory is not a Git repository and `finance-cli` did not exist.
- Confirmed the user owns the masterclass directory with full control.
- Initialized an independent local Git repository on `main`.
- Added repository conventions, governance, initial requirements, architecture, security and testing documentation.
- Specified Version 1 account, category, income, expense, transfer and transaction-query behaviors with stable requirement identifiers.
- Defined technical constraints for time, identifiers, money, persistence, CLI boundaries and resource limits.
- Documented the initial domain model, transfer sequence and requirements-to-test traceability.
- Accepted ADRs for monetary representation, typed UUIDs/injected time and atomic transfers.
- Added an explicit security risk register without claiming unimplemented controls.
- Added the Maven project model targeting Java 25 without preview features.
- Added the Maven Wrapper, JUnit, AssertJ, JaCoCo, Spotless, Checkstyle and Enforcer baseline.
- Added a minimal baseline test confirming the ISO fraction digits used by XOF.
- Documented selected and deliberately deferred dependencies.
- Implemented immutable canonical `Money` values with explicit ISO currency.
- Added safe same-currency arithmetic, explicit rounding, comparison, sign and magnitude operations.
- Added unit, parameterized and deterministic generated property tests.
- Activated blocking JaCoCo thresholds for instruction, line and branch coverage.
- Added typed UUID identifiers for accounts and categories.
- Added Unicode-aware validated names with compatibility-normalized uniqueness keys.
- Added immutable accounts with zero opening balance, same-currency credit/debit and no-overdraft enforcement.
- Added immutable income and expense categories.
- Added immutable income and expense transactions with typed identifiers and UTC audit timestamps.
- Added optional bounded descriptions that reject terminal control characters.
- Enforced category direction, account ownership, currency and positive-amount rules.
- Added exact account balance application for income and expense transactions.
- Added typed transfer identifiers and immutable transfer evidence.
- Added all-or-nothing same-currency transfer calculations returning both updated account states together.
- Verified that internal transfers preserve total assets and remain separate from external cash flow.
- Audited domain imports, disabled tests, debug output, monetary primitives, dependencies and diagnostic text.
- Redacted implicit diagnostic representations that could expose financial or user-entered values.
- Added local milestone evidence and a security review with explicit publication blockers.
- Designed the Version 2 relational model for accounts, categories, external transactions and transfers.
- Accepted persistence decisions for exact minor-unit storage, materialized balances, immutable history and serialized SQLite writes.
- Defined composite foreign keys, optimistic versions, query-driven indexes and atomic write sets before adding SQLite.
- Revised persistence threats and required strict SQLite typing, verified foreign keys and bounded lock handling.
- Reviewed Xerial SQLite JDBC 3.55.0.0 for maintenance, compatibility, license, packaging and newly published vulnerabilities.
- Rejected dependency admission because the candidate bundles SQLite 3.55.0 with enabled FTS5 affected by CVE-2026-152923.
- Defined objective re-review criteria without adding a snapshot, unofficial native binary or vulnerable runtime dependency.
- Adopted PostgreSQL through pgJDBC 42.7.15 after reviewing the security release, license, packaging and Java compatibility.
- Reframed DEP-001 as non-applicable to the selected runtime without claiming the upstream SQLite vulnerability is fixed.
- Added an offline JDBC service-loading test and documented the external-server, credentials, TLS and backup consequences.
- Added an opt-in PostgreSQL integration profile that requires explicit test-only environment variables and cannot silently target another database.
- Verified PostgreSQL 17.11 connectivity with a non-superuser, non-database-creator, non-role-creator account and a dedicated schema.
- Verified native UUID and signed `BIGINT` storage, explicit rollback and a bounded `SELECT ... FOR UPDATE` lock timeout.
- Added Flyway 13.15.0 through its open-source Java API with clean and automatic baselining disabled.
- Added the immutable V001 PostgreSQL migration for accounts, categories, external transactions, transfers and query-driven indexes.
- Added startup migration and checksum validation plus executable schema and financial-constraint evidence.
- Implemented PostgreSQL account and category creation/loading through persistence-neutral ports.
- Mapped UUID, exact minor-unit balances, currency metadata, names, category types and optimistic versions back into validated domain objects.
- Translated named PostgreSQL uniqueness constraints into precise identifier and normalized-name outcomes; all other SQL failures remain redacted technical exceptions.
- Implemented atomic PostgreSQL commits for external transactions and transfers with immutable evidence and materialized balances.
- Locked transfer accounts in canonical UUID order, checked optimistic versions, mapped duplicate history identifiers to conflicts and rolled back every partial write.
- Implemented PostgreSQL account pages ordered by normalized name and identifier with database-side offset and limit bounds.
- Implemented unified PostgreSQL history across external transactions and both transfer sides with inclusive date, category, entry-kind, pagination and stable ordering semantics.
- Audited all 31 validated PostgreSQL constraints by catalog type and exercised cross-entity currency, category-kind and distinct-transfer rejections.
- Verified the exact definitions and planner eligibility of all four query-driven history indexes on PostgreSQL 17.11.
- Reconciled materialized zero-opening balances against complete income, expense and both transfer-side histories on PostgreSQL.
- Verified with two synchronized database writers that one optimistic update commits, one conflicts, the version increments once and only one history row remains.
- Implemented a persistence-neutral exact `Money` to signed 64-bit minor-unit codec with no JDBC dependency.
- Added typed, redacted failures for storage-capacity overflow and incompatible persisted currency metadata.
- Exercised XOF, EUR, USD, KWD, both signed `long` boundaries and 10,000 deterministic round trips.
- Corrected the root build-output ignore rule so the planned `adapter.out` package cannot be hidden from Git.
- Added persistence-neutral account and category repository ports with atomic uniqueness outcomes.
- Added versioned account state and an atomic financial unit-of-work contract for external transactions and transfers.
- Verified the contracts with a test-only memory adapter that rejects stale writes without partial history or balances.
- Added account and category creation input ports, validated commands and application services with injected typed identifiers.
- Replaced ambiguous repository booleans with precise created, identifier-conflict and name-conflict outcomes.
- Translated uniqueness and generated-identifier conflicts into redacted application exceptions without partial creation.
- Added validated input ports and application services for income, expense and same-currency internal transfers.
- Injected clocks and typed identifier generators so audit timestamps and evidence identifiers remain deterministic.
- Coordinated every external transaction with its account effect and every transfer with both account effects through one atomic unit-of-work call.
- Added redacted missing-resource and commit-conflict failures while preserving history and balances on rejection.
- Added bounded account listing ordered by normalized name and identifier without cross-currency aggregation.
- Added unified transaction-history search with inclusive date, category and entry-kind filters.
- Classified transfer sides explicitly as incoming or outgoing and kept them separate from external cash flow.
- Enforced stable history ordering by occurred date, audit timestamp and identifier with a maximum page size of 200.

## Validated decisions

- Java 25 LTS target.
- Apache License 2.0.
- Configurable default currency, initially XOF.
- `BigDecimal`-based monetary representation with explicit currency validation.
- Overdraft forbidden by default.
- Base package `io.github.bambino48.financecli`.
- Pragmatic hexagonal architecture.
- Canonical monetary scale follows the currency fraction digits with `RoundingMode.UNNECESSARY`.
- Same-currency transfers are atomic application use cases spanning two account states.
- Domain identifiers are typed UUID wrappers; current time is provided through an injected `Clock`.
- `FINANCE-QG-001` adopted as a progressively enabled target.
- GitHub repository intended to become public only after an explicit publication review.
- Persist money as signed 64-bit minor units with explicit currency fraction digits; never use SQLite `REAL` for money.
- Keep immutable financial history and a materialized account balance consistent inside one unit of work.
- Superseded the earlier SQLite `BEGIN IMMEDIATE` decision with PostgreSQL row locking in ADR-0008.

## Environment findings

- PowerShell 7.7.0, Git 2.56.1 and Maven 3.10.0 are available.
- Eclipse Temurin OpenJDK 25.0.5.1+2 LTS is installed and available for target-runtime validation.
- Maven still uses OpenJDK 26.0.2.1 unless the build process explicitly selects the installed JDK 25.
- Direct `java` resolution uses an obsolete Oracle Java 8 shim while `javac` resolves to JDK 26.
- Temurin JDK 17.0.16 is also installed.
- GitHub CLI 2.106.1 is installed, but authentication is not currently usable; the audit also observed DNS failure reaching GitHub.
- The C: drive had 33.1 GB free during the audit.

## Tests and quality evidence

- `.\mvnw.cmd --batch-mode verify` completed successfully on 2026-12-16 using Maven 3.10.3 and OpenJDK 26.0.2.1 with Java release target 25.
- Tests: 1 run, 0 failures, 0 errors, 0 skipped.
- Enforcer: Maven version, Java version and dependency convergence rules passed.
- Spotless: 23 checked files required no changes.
- Checkstyle: 0 violations.
- JaCoCo attached successfully but skipped its report because no production classes exist yet.
- The produced JAR is intentionally empty until Phase D introduces the first domain class.
- Spotless reported an upstream `sun.misc.Unsafe` deprecation warning on JDK 26; it did not affect the build result.
- Maven 3.10.3 archive verification matched Apache's published SHA-512; the wrapper pins the derived SHA-256.
- A second `clean verify` produced the same JAR SHA-256 (`DB32FCFD0B7BBEBB407E92955940A16B78FBE46D54C8E82D975925A6857815C0`), confirming reproducibility for the current empty artifact.
- Money validation: `.\mvnw.cmd --batch-mode clean verify` passed with 21 tests, 0 failures, 0 errors and 0 skipped.
- Money coverage: 243/243 instructions, 46/46 lines and 12/12 branches covered (100% for each metric).
- Spotless and Checkstyle passed with 0 formatting changes required and 0 violations after the final formatting run.
- The first attempt exposed an incorrect rounding expectation in a test (`10.00 × 0.333`); the test input was corrected to `0.3331` without weakening production behavior or quality controls.
- Account/category validation: `.\mvnw.cmd --batch-mode clean verify` passed with 48 tests, 0 failures, 0 errors and 0 skipped.
- Account/category coverage: 605/605 instructions, 124/124 lines and 32/32 branches covered (100% for each metric).
- Account properties exercise 10,000 deterministic positive XOF amounts and verify that credit followed by debit restores the original account state.
- Transaction validation: `.\mvnw.cmd --batch-mode clean verify` passed with 65 tests, 0 failures, 0 errors and 0 skipped.
- Transaction coverage: 921/921 instructions, 189/189 lines and 44/44 branches covered (100% for each metric).
- Transaction properties exercise 10,000 deterministic positive XOF amounts and verify that equal income and expense restore the initial balance.
- Transfer validation: `.\mvnw.cmd --batch-mode clean verify` passed with 76 tests, 0 failures, 0 errors and 0 skipped.
- Transfer coverage: 1,149/1,149 instructions, 242/242 lines and 52/52 branches covered (100% for each metric).
- Transfer properties exercise 10,000 deterministic account pairs and verify conservation of total assets and immutability of both original accounts.
- Final engine audit validation: `.\mvnw.cmd --batch-mode clean verify` passed with 78 tests, 0 failures, 0 errors and 0 skipped.
- Final engine audit coverage: 1,180/1,180 instructions, 241/241 lines and 54/54 branches covered (100% for each metric).
- Two independent post-hardening `clean verify` builds produced the same JAR SHA-256 (`333FAA2D0BC45DFFB53F63016BB985A4CBB77AC7B8A8675395752B4900E9492C`), confirming reproducibility before the audit commit.
- Relational-design validation: `.\mvnw.cmd --batch-mode verify` passed with 78 tests, all blocking coverage checks met, no formatting changes required and 0 Checkstyle violations.
- SQLite dependency-review validation: `.\mvnw.cmd --batch-mode verify` passed with 78 tests, all blocking coverage checks met, 29 formatted documentation files clean and 0 Checkstyle violations; no SQLite dependency was present.
- Actual Java 25 validation: process-scoped Temurin 25.0.5.1+2 ran the full quality gate successfully with 78 tests, all blocking coverage checks met, 30 documentation files and 44 Java files clean, and 0 Checkstyle violations; the initial run used `clean verify` and the final documentation-only confirmation used `verify`.
- Minor-unit codec validation under Temurin 25: `clean verify` passed with 90 tests, 0 failures, 0 errors and 0 skipped; JaCoCo covered 1,270/1,270 instructions, 258/258 lines and 60/60 branches.
- Persistence-port validation under Temurin 25: `clean verify` passed with 98 tests, 0 failures, 0 errors and 0 skipped; JaCoCo covered 1,307/1,307 instructions, 266/266 lines and 62/62 branches.
- Account/category creation-service validation under Temurin 25: `clean verify` passed with 107 tests, 0 failures, 0 errors and 0 skipped; JaCoCo covered 1,495/1,495 instructions, 308/308 lines and 68/68 branches.
- Financial-operation service validation under Temurin 25: `clean verify` passed with 118 tests, 0 failures, 0 errors and 0 skipped; JaCoCo covered 1,854/1,854 instructions, 393/393 lines and 74/74 branches.
- Query-service validation under Temurin 25: `clean verify` passed with 123 tests, 0 failures, 0 errors and 0 skipped; JaCoCo covered 2,283/2,283 instructions, 474/474 lines and 116/116 branches.
- PostgreSQL transaction-baseline validation under Temurin 25 and PostgreSQL 17.11: `clean verify -Pintegration` passed with 124 unit tests and 4 integration tests, 0 failures, 0 errors and 0 skipped; all blocking coverage, formatting and Checkstyle checks passed.
- PostgreSQL migration validation under Temurin 25 and PostgreSQL 17.11: `clean verify -Pintegration` passed with 125 unit tests and 6 integration tests, 0 failures, 0 errors and 0 skipped; V001 applied once, the repeat run applied zero migrations, and Flyway checksum validation passed.
- PostgreSQL core-repository validation under Temurin 25 and PostgreSQL 17.11: the standard `clean verify` passed with 130 tests without Docker, then `clean verify -Pintegration` passed with the same 130 unit tests plus 7 integration tests; both runs had 0 failures, 0 errors and 0 skipped.
- PostgreSQL financial-unit-of-work validation under Temurin 25 and PostgreSQL 17.11: the standard `clean verify` passed with 139 tests, then `clean verify -Pintegration` passed with the same 139 unit tests plus 8 integration tests; both runs had 0 failures, 0 errors and 0 skipped, and all blocking coverage, formatting and Checkstyle checks passed.
- PostgreSQL query-repository validation under Temurin 25 and PostgreSQL 17.11: the standard `clean verify` passed with 143 tests, then `clean verify -Pintegration` passed with the same 143 unit tests plus 9 integration tests; ordering, inclusive filters, pagination and transfer-side classification passed with 0 failures, 0 errors and 0 skipped.
- PostgreSQL constraint-and-index validation under Temurin 25 and PostgreSQL 17.11: `clean verify -Pintegration` passed with 143 unit tests and 12 integration tests, 0 failures, 0 errors and 0 skipped; 31 validated constraints, four exact history-index definitions, four eligible `EXPLAIN` plans and cross-entity SQLSTATE rejections were verified.
- PostgreSQL integration-hardening validation under Temurin 25 and PostgreSQL 17.11: `clean verify -Pintegration` passed with 143 unit tests and 14 integration tests, 0 failures, 0 errors and 0 skipped; reconstructed balances matched 650 and 250 minor units, while synchronized writers produced exactly one commit, one conflict, one version increment and one history row.
- Requirements are mapped to planned unit, property, contract and integration evidence.
- `FINANCE-QG-001` is documented but not yet automated.

## Security status

- No real financial data has been introduced.
- Database dumps, backups, exports, reports, secrets and keys are excluded by `.gitignore`.
- Initial trust boundaries and threats are documented.
- Fifteen security risks are tracked; no unimplemented control is marked complete.
- Dependency versions are pinned; dependency convergence is enforced.
- Automated vulnerability scanning and SBOM generation are not yet active and no vulnerability-free claim is made.
- Maven dependency analysis reports the known aggregate-dependency warning for `junit-jupiter`; API and Params are used directly and the engine is loaded at test runtime.
- Encryption at rest remains undecided and is not claimed.
- SQLite JDBC is not present in the build. pgJDBC 42.7.15 is pinned; DEP-001 is not applicable to the selected runtime.

## Known risks and remaining work

- Global Java command resolution remains mixed; canonical builds must select Temurin 25 explicitly until the user chooses to alter global environment settings.
- Re-authenticate GitHub CLI and verify network access before remote repository work.
- Audit and select exact dependency versions during technical initialization.
- Validate Phase B decisions before implementing the financial domain.
- Integrate Picocli and establish the executable command boundary during activity 44.
- Verify production runtime-role grants and TLS configuration before a non-loopback deployment.
- No GitHub Issues, milestones, pull requests or remote repository exist yet.
- jqwik 1.10.x is not adopted because its JUnit Platform 1.x baseline conflicts with JUnit 6 and its output is unsuitable for agent automation.

## Important commits

- `chore: initialize finance-cli repository` — foundation commit represented by this journal state.
- `docs: define finance domain and architecture` — Phase B design commit represented by this journal state.
- `chore: establish reproducible Java build` — Phase C build commit represented by this journal state.
- `feat: implement exact money value object` — Money domain commit represented by this journal state.
- `feat: model accounts and categories` — account/category commit represented by this journal state.
- `feat: add income and expense transactions` — transaction commit represented by this journal state.
- `feat: implement atomic account transfers` — transfer commit represented by this journal state.
- `security: audit in-memory financial engine` — milestone audit commit represented by this journal state.
- `docs: design relational persistence model` — relational-design commit represented by this journal state.
- `security: defer vulnerable sqlite jdbc baseline` — dependency-review commit represented by this journal state.
- `docs: record java 25 runtime validation` — target-runtime evidence commit represented by this journal state.
- `feat: add exact minor-unit money codec` — persistence-neutral codec commit represented by this journal state.
- `feat: define atomic persistence ports` — application output-port commit represented by this journal state.
- `feat: add account and category creation services` - persistence-neutral creation-use-case commit represented by this journal state.
- `feat: add atomic financial operation services` - income, expense and transfer application-service commit represented by this journal state.
- `feat: add deterministic financial queries` - bounded account and unified history query commit represented by this journal state.
- `feat: add postgresql query repositories` - deterministic PostgreSQL account and history reads represented by this journal state.
- `test: verify postgresql constraints and indexes` - executable catalog, integrity and query-plan evidence represented by this journal state.
- `test: harden postgresql integration evidence` - balance reconciliation and concurrent conflict evidence represented by this journal state.
- `build: adopt postgresql jdbc baseline` - PostgreSQL dependency and architecture decision represented by this journal state.
- `test: verify postgresql transaction baseline` - isolated PostgreSQL integration evidence represented by this journal state.
- `feat: add initial postgresql migration` - Flyway schema and checksum validation represented by this journal state.

## Next activity

Activity 44 delivered the Picocli entry point and executable JAR. The root command exposes help and version, and invalid arguments return exit code 2 without echoing their values.

Activity 45 registered the command hierarchy for storage initialization, accounts, categories, income, expenses, transfers and transaction history. Group and command help are available. Pending operations return exit code 1.

Activity 46 connected account creation, paginated listing and balance lookup by normalized name to the application services and local PostgreSQL.

Activity 47 connected category creation to the application service and PostgreSQL, with an explicit income or expense type and normalized name uniqueness within that type.

Activity 48 connected income and expense recording to the existing atomic application service through normalized account names and category names scoped by transaction type.

Activity 49 connected the transfer command to the atomic transfer application service.

Activity 50 exposed paginated history and search through the CLI, using the existing unified transaction query service.

Activity 51 added inclusive amount filters and date or amount sorting before pagination.

Activity 52 centralized CLI diagnostics and distinguished rejected operations, invalid input, and technical failures.

Activity 53 added nested help topics, command examples and an explicit option to disable ANSI colors.

Activity 54 added executable JAR workflows to the PostgreSQL integration profile.

Activity 55 prepared the milestone 02 distribution ZIP as a local snapshot. The Java 25 integration build passed 170 unit tests and 16 integration tests on PostgreSQL 17.11. The extracted JAR matched the tested artifact byte for byte, printed its version, and read the persisted 650 XOF test balance.

Activity 56 added the immutable budget model, typed identity and tests for expense categories and positive exact spending limits.

Activity 57 added required budget periods with inclusive bounds and a calendar-month factory.

Activity 58 added exact PostgreSQL expense totals by category, budget period and currency.

Activity 59 added on-demand budget status and an alert carrying the exact excess above the limit.

Activity 60 added immutable savings goals with a typed identity, a validated name and a strictly positive monetary target.

Activity 61 added immutable contribution history and exact totals per savings goal.

Activity 62 added exact savings progress snapshots and a rounded display percentage.

Activity 63 added immutable recurring income and expense rules with calendar-anchored occurrence dates.

Activity 64 added bounded scheduling and idempotent posting for recurring transactions.

Activity 65 added the text dashboard with account counts and exact balances grouped by currency.

Activity 66 added exact external cash flow totals for inclusive financial dates and separate currencies.

Activity 67 added the monthly financial report with exact cash flow totals by currency for a full calendar month.

Activity 68 added annual financial reporting with exact cash flow totals by currency for a full calendar year.

Activity 69 added an expense report that ranks category totals within each currency for an inclusive date range.

Activity 70 added a financial period comparison for income, expenses and net flow by currency.

Activity 71 added cash flow forecasts using the historical daily rate for each currency.

Activity 72 added a private CSV transaction export with formula neutralization and no-overwrite publication.

Activity 73 added private JSON transaction exports with exact decimal amounts.

Activity 74 added regression tests for exact PostgreSQL aggregates beyond BIGINT, overlapping periods,
category ranking, empty periods and forecast scaling before rounding.

Activity 75 prepared a local audit, distribution guide and draft release notes. The initial audit
identified CLI and persistence gaps that were addressed by the follow-ups below.
The first follow-up added PostgreSQL migration V002 and monthly budget creation, listing and status in the CLI.
The savings follow-up added migration V003 and CLI workflows for creating goals, recording contributions,
reading contribution history and checking progress.
The recurrence follow-up added migration V004 and CLI workflows for creating, listing and running persisted rules.
The initialization follow-up added `init` to apply pending PostgreSQL migrations and validate Flyway history from the CLI.
The second audit reviewed the corrected CLI and distribution. Version 0.1.0 was approved for a
local build. FinanceCLI 0.1.0 was subsequently published on GitHub.

Activity 76 proposed the double-entry ledger model in ADR-0009 and verified legacy asset
balance effects for income, expenses and transfers in XOF and KWD.

Activity 77 introduced positive debit and credit amounts and immutable groups that balance
independently in each currency. Activity 78 will attach account identities to accounting entries.

Activity 78 modeled asset, nominal and opening equity accounts and linked them to immutable
journal entries with account currency and balance validation.

Activity 79 added a read-only, paginated accounting journal over committed PostgreSQL history.

Activity 80 centralized exact debit and credit totals by currency. The CLI verifies each operation
in a journal page before displaying its totals.

Activity 81 added atomic compensating entries for external operations and transfers. To correct an operation, reverse it and record the replacement separately.

Activity 82 added read-only reconciliation of stored account balances with all journal asset movements, including reversals.

Activity 83 added bounded UTF-8 CSV import with validation and atomic account and journal updates.

Activity 84 rejects exact duplicates in CSV batches and active history under the account lock.

Activity 85 added read-only CSV matching with unique, missing and ambiguous results against active account history.

Activity 86 added configurable currency defaults, an ISO precision catalog and explicit rounded conversion previews.

Activity 87 added atomic cross-currency transfers with explicit exchange quotes and rounding.
Migration V006 retains both posted amounts and the conversion evidence. History uses each account's
amount, the journal balances per currency using clearing accounts, and reversal and reconciliation
use the original asset postings. Verified with 311 unit tests and 24 PostgreSQL 18 integration tests
from the CLI JAR, including the compensating entry. A separate V005 upgrade check preserved an
existing same-currency transfer and its reversal. The rebuilt local distribution ZIP and its
SHA-256 sidecar were verified.

Activity 88 added an indexed, read-only exchange-rate history over the evidence persisted
by transfers. The CLI filters by directed currency pair and inclusive financial dates, pages
deterministically, and preserves exact rates and rounding modes with their reversal links.
Verified with 313 unit tests and 25 PostgreSQL 18 integration tests. A separate V006-to-V007
upgrade check confirmed that already posted and compensated transfers retain their evidence.

Activity 89 added 1,200 reproducible cross-currency cases across four currencies and rounding
modes. Each case verifies balance independently by currency and exact reversal on every ledger
account. PostgreSQL integration verifies that an unaffordable reversal rolls back both balances,
their versions and the reversal link. Competing retries apply one compensation and reconcile
both accounts without changing the original rate and rounding. Maven verify passed with 314
unit tests, 26 PostgreSQL 18 integration tests, JaCoCo, Spotless and Checkstyle.

Activity 90 audited the accounting milestone and prepared a local 0.2.0-rc.1 candidate and
draft publication notes. A clean verification passed with 314 unit tests and 26 PostgreSQL
18.7 integration tests. Packaging now preserves the Commons notices. Verified the corrected
ZIP and SHA-256, fresh installation and upgrade from the tagged 0.1.0 JAR. The final version,
release commit, automated dependency review and publication remain pending.

The user approved version 0.2.0. OSV checked 21 resolved Maven libraries and four embedded
pgJDBC components. The raw report retains two SCRAM matches covered by the pgJDBC 42.7.15
driver fix. Clean verification passed with 314 unit tests and 26 PostgreSQL 18.7 integration
tests. Verified the final 0.2.0 ZIP and checksum, fresh setup and upgrade from 0.1.0. The release
commit, tag, push and publication remain pending.

Milestone 04 was published as v0.2.0 on commit 3ecd0ac. Activity 91 revised the threat model
against that release, updated the risk register and security policy, and added a test for
the fixed PostgreSQL loopback and schema boundary. Maven verify passed with 315 unit tests,
26 PostgreSQL 18.7 integration tests, JaCoCo, Spotless and Checkstyle. Local file permission
verification remains the focus of activity 92.

Activity 92 audited Windows NTFS permissions with synthetic fixtures. The regression test
checks the owner ACL before export data is written and after publication. Maven verify passed
with 316 tests. Parent-directory trust, operational storage and the Git exclusion gaps are
recorded in the local permissions audit for activity 93.

Activity 93 added Git exclusions for dumps and PostgreSQL password files and hardened
private exports with directory ownership and POSIX directory-mode checks, no-follow
opening, and two permission checks. Maven verification passed on Windows with 317 unit
tests executed, one POSIX-only unit test skipped, and 26 PostgreSQL integration tests.
A separate Ubuntu WSL smoke test of the adapter confirmed refusal of shared POSIX
directories, file mode 0600, and refusal and cleanup on permission drift.

Activity 94 compared volume, file, column and application encryption. ADR-0010 proposes
OS-managed encryption for local storage and independent encryption for off-volume backups,
pending the key-custody and recovery validation in activity 95. A synthetic PostgreSQL
dump and restore verified that the custom archive needs no archive key. Windows denied
read-only BitLocker status inspection, so host volume protection remains unverified.

Activity 95 documented key custody, rotation, retirement and recovery. A reproducible
GnuPG drill on Ubuntu WSL verified file permissions, isolation of old and new recipients,
failure without a usable private key, exact recovery from escrow and verified re-encryption
using synthetic fixtures. Volume recovery and production provisioning remain unverified.

Activity 96 added opt-in SLF4J audit events for CLI completion, rejection, invalid input and
technical failure. Events carry UTC timestamps, registered actions, outcomes and exit codes.
The packaged JAR verifies stderr routing and redaction without changing financial stdout.
Maven verification passed with 320 executed unit tests, one POSIX-only test skipped on Windows,
and 27 PostgreSQL integration tests. The two new SLF4J artifacts returned no OSV advisories
during review.

Activity 97 reviewed JDBC query composition and changed transaction matching to a fixed
SQL statement with one bound JSON batch and one bound account ID. The packaged regression
verifies literal punctuation across import, search and matching and confirms account isolation.
Maven verification passed with 320 unit tests executed, one POSIX-only test skipped on
Windows and 28 PostgreSQL integration tests.

Activity 98 shared the output control-character policy across financial CLI fields and
CSV import/export. CSV formula-prefix detection now covers leading combining marks,
and JSON export preserves the stored description. Packaged tests verify terminal and CSV
neutralization against synthetic persisted text. Maven verification passed with 325 executed
unit tests, one POSIX-only test skipped on Windows, and 29 PostgreSQL integration tests.

Activity 99 added the backup command. It streams a custom financecli schema dump into GnuPG
and publishes the encrypted output through the private, no-overwrite file writer. Unit and
packaged tests cover encryption, archive readability, existing destinations, tool failures
and cleanup. Maven verification passed with 329 unit tests executed, one POSIX-only test
skipped on Windows, and 30 PostgreSQL integration tests with the external tools configured.

Activity 100 added backup-verify. It checks authenticated OpenPGP decryption and reads the
custom archive through pg_restore without executing SQL or writing plaintext. An optional
trusted SHA-256 digest is checked against the same input bytes. The packaged tests reject
altered, truncated and unencrypted copies and a mismatched digest. Maven verification passed
with 332 executed unit tests, one POSIX-only test skipped on Windows, and 30 PostgreSQL
integration tests.

Activity 101 added restore into a distinct empty recovery database. It validates a private
encrypted snapshot against a required trusted SHA-256 and uses pg_restore in a single
transaction. The incident runbook covers validation and cutover. Packaged tests recover
a synthetic balance, history and Flyway state, reconcile the recovered account and reject
a wrong digest, original database and populated target. Maven verification passed with
334 executed unit tests, one POSIX-only test skipped on Windows and 30 PostgreSQL
integration tests.

Activity 102 added PostgreSQL regression coverage for competing cross-currency transfers,
invalid persisted currency precision, an altered encrypted archive paired with its recalculated
digest, and a recovery target already locked by another session. The 32 integration tests
passed. After a style-only correction to the test source, Maven verify passed with 334 executed
unit tests, one POSIX-only test skipped on Windows, JaCoCo, Spotless and Checkstyle.

Activity 103 reviewed 23 Maven dependencies and four components embedded in pgJDBC.
The OSV matches, upstream fix assessment, local build verification and remaining scope
are documented in [the dependency review](../security/dependency-review.md).

Activity 104 reran the security regression suite using disposable PostgreSQL databases
and a restricted role. The first local run exposed missing fixture settings for the
test role and JDBC schema. After configuring both, Maven verified 334 unit tests
and 33 integration tests, including 32 PostgreSQL scenarios and a new distribution
license test. One POSIX-specific unit test was skipped on Windows. The scenarios
include SQL text handling, CSV and terminal output, audit redaction, encrypted
backup integrity and recovery, concurrency and corrupt records. The disposable-key
script separately verified backup key rotation and recovery. The distribution test
confirmed all four pgJDBC embedded license files match the source archive byte for byte,
correcting the earlier archive inspection result. No publication was performed.

Activity 105 audited the fifth milestone and prepared a local distribution candidate,
an updated packaged guide and draft release notes. The Maven build passed 334 unit tests
with one POSIX-specific skip, the distribution license test and the enabled quality gates.
The candidate ZIP passed entry, checksum and extracted CLI checks. The 32 PostgreSQL
scenarios from activity 104 remain the full integration evidence because activity 105
changed only packaging documentation. See [the readiness audit](../releases/milestone-05-readiness.md).
Version approval and publication remain pending.

The user approved 0.3.0 for milestone 5. Maven rebuilt the versioned distribution
and passed the unit suite and the pgJDBC distribution license test. The ZIP,
extracted executable and accompanying SHA-256 were verified locally. The artifacts
are `target/finance-cli-0.3.0-distribution.zip` and its `.sha256` sidecar. Tag creation,
push and publication remain pending.

The 0.3.0 release revision includes the milestone 5 security and recovery work. The
versioned distribution and checksum were approved for GitHub publication under v0.3.0.

Milestone 5 was published on GitHub as v0.3.0 at commit fc8e2c7. Activity 106
audited the released architecture and documented the observed package dependencies,
transaction boundaries and refactoring priorities in the
[architecture audit](../architecture/milestone-06-audit.md). The source inventory
and Java bytecode checks confirmed the core dependency direction. Maven passed
334 unit tests and the distribution test, with one POSIX-specific skip on Windows.

Activity 107 centralized PostgreSQL configuration and wired import, transfer,
reconciliation and reporting through the CLI registry. Input-adapter source files
importing output adapters decreased from 25 to 19. CSV parsing stays at the CLI
boundary. The application service resolves the account and categories and submits
one ordered batch through the atomic PostgreSQL writer.

All 32 PostgreSQL scenarios and the distribution test passed on the first integration
run. The line coverage gate initially failed, so tests were added for the CLI
registry and forecast wiring. The final Maven verification passed the quality gates,
340 unit tests and the distribution license test, with one POSIX-specific skip on
Windows. The final run did not repeat the live PostgreSQL suite after the registry
test seam was added. The JAR help and version commands were checked without database
configuration.

Activity 108 consolidated the deterministic property suite for three monetary scales,
same-currency conservation, FX rounding and per-currency posting balance. Five JUnit
classes exercised 125,000 generated cases. The versioned Maven Wrapper verification
passed 351 unit tests and the distribution license test, with one POSIX-specific skip
on Windows. The live PostgreSQL suite was outside this test-only change.

Activity 109 added and executed the opt-in PIT Maven profile on Java 25 and
JUnit Platform 6.1.3. The domain and application campaign generated 279 mutants:
250 killed, 14 survived and 15 uncovered. Maven verification completed with
351 passing unit tests and one Windows POSIX skip. The HTML and XML reports
were verified locally under `target/pit-reports/`.

Activity 110 implemented and ran the opt-in executable CLI benchmark against
PostgreSQL 18.7 with 10,000 and 100,000 synthetic transactions. All 35 measured
invocations passed their result checks. Medians, ranges and reproduction steps
are in the [performance baseline](../testing/performance-baseline.md). The selected
Maven run passed the benchmark, 351 unit tests and the enabled quality checks.
One POSIX-specific unit test was skipped on Windows. The full PostgreSQL
functional suite was outside this run.

Activity 111 optimized journal reconciliation with direct asset aggregation and
early filtering for a named account. The A/B fixture used 100,100 synthetic
transactions and verified equivalent row and CLI results. PostgreSQL SQL medians
went from 1,127.1 to 340.9 ms for all accounts and from 742.8 to 22.8 ms for
one account. Maven passed 351 unit tests, 32 PostgreSQL tests, the benchmark
and the distribution test. One POSIX-specific unit test was skipped on Windows.
See the [performance baseline](../testing/performance-baseline.md).

Activity 112 consolidated FINANCE-QG-001 with an opt-in report evidence check
for the Maven quality, integration and mutation profiles. The fresh run passed
352 unit tests, the selected distribution test and the PIT campaign. One
POSIX-specific unit test was skipped on Windows. The full PostgreSQL suite
was last run in activity 111. The quality profile rejected synthetic missing,
malformed and stale evidence. See the [test strategy](../testing/strategy.md).

Activity 113 generated CycloneDX 1.6 JSON and XML with 12 identical Maven runtime
components and checked the dependency references. FINANCE-QG-001 passed with
352 unit tests executed and one POSIX-specific skip on Windows.

Activity 114 restricted GitHub Actions permissions to read-only repository access
for the verification job, disabled credential persistence and shared Maven
caching, and enabled quality, SBOM and distribution checks on Ubuntu 24.04.
The two pinned action commits matched their upstream tags. Actionlint 1.7.12
passed, and the equivalent Maven build passed locally on Windows with 352 unit
tests and the distribution license test. One POSIX test was skipped. Hosted
runner execution remains unverified.

Activity 115 used two fresh Maven build directories on Windows with Temurin 25.0.5.1.
Both builds passed FINANCE-QG-001. The standard and executable JARs, distribution ZIP,
and CycloneDX JSON and XML matched byte for byte and by SHA-256. See the
[test strategy](../testing/strategy.md) for the comparison script.

Activity 116 built a portable ZIP and Unix tarball with Java 25 launchers.
Both archives contain the same five files. Windows and Ubuntu WSL passed the
version and command help smoke tests from a path containing spaces. Maven quality
and distribution checks passed. The CI matrix includes native macOS verification,
which remains pending a hosted run.

Activity 117 expanded the packaged user guide with platform installation, PostgreSQL
provisioning, a first session, upgrade and troubleshooting instructions. Both
archives contain the updated guide. All ten first-session commands ran against a fresh
synthetic PostgreSQL database. A second init applied zero migrations. Maven passed
the quality gate and the distribution test.

Activity 118 added an opt-in terminal demonstration and a synthetic statement.
The packaged CLI verified CSV import and matching, duplicate rejection, JSON export,
and a cross-currency transfer and reversal with zero reconciliation discrepancies.
Maven passed the demonstration, distribution test and FINANCE-QG-001 with 352 unit tests.

Activity 119 verified the published v0.3.0 archive, inspected the GitHub branch
controls and CI failure, and reran the local quality, SBOM and distribution checks.
The [final audit](../releases/milestone-06-final-audit.md) records remaining release items.

Activity 120 prepared the proposed 0.4.0 release locally. Two fresh Maven builds
passed the quality gate and produced six byte-identical artifacts. The ZIP and
tarball launched on Windows and Ubuntu WSL. The release assets, SHA256SUMS and
terminal transcripts are under `target/activity-120-release/`. The
[final audit](../releases/milestone-06-final-audit.md) tracks pending validation.

FinanceCLI [v0.4.0](https://github.com/Bambino48/finance-cli/releases/tag/v0.4.0)
was published from commit `3e36f92` with the ZIP, tarball, JSON and XML SBOMs,
and SHA256SUMS. GitHub's digests matched all five local files.

The release commit's CI passed on Ubuntu, failed on Windows due to unquoted
Maven profile commas in PowerShell, and was cancelled before running on macOS.
Workflow fix `27398c6` passed the [Windows, Ubuntu and macOS matrix](https://github.com/Bambino48/finance-cli/actions/runs/51996922905)
on `main`. GitHub branch protection requires all three Actions checks on
`main`, including for administrators.

After [PR #1](https://github.com/Bambino48/finance-cli/pull/1) merged at
`a6d6ea9`, the macOS check was cancelled twice while waiting for a hosted
runner. On December 27, 2026, only the macOS job was rerun and it passed.
The [post-merge CI run](https://github.com/Bambino48/finance-cli/actions/runs/52008203141/attempts/3)
finished successfully on Windows, Ubuntu 24.04 and macOS. The Windows and
Ubuntu results carried over from the original attempt.

[PR #2](https://github.com/Bambino48/finance-cli/pull/2) was squash-merged
into `main` at `dac5eab`. It updated the release documentation and switched
the macOS job to the hosted `macos-15-intel` runner while retaining the check
name required by branch protection. The
[post-merge CI](https://github.com/Bambino48/finance-cli/actions/runs/52168956470)
passed on Windows, Ubuntu 24.04 and macOS Intel.

[PR #3](https://github.com/Bambino48/finance-cli/pull/3) was squash-merged
into `main` at `86de735`, integrating the updated progress log and final
audit. The [post-merge CI](https://github.com/Bambino48/finance-cli/actions/runs/52171227433)
passed on Windows, Ubuntu 24.04 and macOS 15 Intel.

[PR #4](https://github.com/Bambino48/finance-cli/pull/4) was squash-merged
into `main` at `fcfe2b5`, integrating the updated progress log and final
audit. The [post-merge CI](https://github.com/Bambino48/finance-cli/actions/runs/52173003150)
passed on Windows, Ubuntu 24.04 and macOS 15 Intel.

The [portfolio demonstration](../../README.md#portfolio-demonstration) is complete.
Three screenshots from verified FinanceCLI v0.4.0 runs with synthetic data show
statement import and matching, a cross-currency transfer, and its reversal with
zero journal discrepancies.

The [portfolio ZIP](https://github.com/Bambino48/finance-cli/releases/download/v0.4.0/FinanceCLI-v0.4.0-Portfolio.zip)
was added to the existing v0.4.0 release. It contains both portfolio PDFs, the
three screenshots and a page of useful links. [PR #7](https://github.com/Bambino48/finance-cli/pull/7)
added the download link to the public README and was squash-merged into `main`
at `6a11893`. The [post-merge CI](https://github.com/Bambino48/finance-cli/actions/runs/52197664976)
passed on Windows, Ubuntu 24.04 and macOS 15 Intel.
