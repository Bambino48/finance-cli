# Activity 106 — Architecture audit

Baseline: FinanceCLI 0.3.0, commit `fc8e2c7`. Reviewed the Java packages, dependency
directions, CLI composition, persistence and transaction boundaries, test coverage,
and the published operational guides against ADR-0001 and the milestone 6 brief.
The audit covers the local source and executable.

## Architecture as implemented

| Layer | Java files | Observed role |
| --- | ---: | --- |
| Domain | 45 | Money, accounting invariants, identifiers and financial rules. Imports only project domain classes and the JDK. |
| Application | 55 | Use cases, models and ports. Depends on the domain and the JDK. |
| Input adapters | 35 | Picocli commands, CLI validation and rendering. Also construct concrete repositories and services. |
| Output adapters | 30 | PostgreSQL, migrations, file handling, reporting queries and backup/recovery tooling. No imports from input adapters. |
| Shared adapter code | 1 | Output text sanitization used by CLI rendering and CSV export. |

The source import inventory covered all 166 production Java files. The compiled
audit used `jdeps --multi-release 25 -verbose:class --class-path target/finance-cli-0.3.0-cli.jar target/classes`.
All 1,055 dependency lines originating in the core matched the expected direction:
domain to domain or JDK, and application to application, domain or JDK. The inventory
also confirmed that there is no separate `bootstrap` package at this baseline.

Financial writes preserve explicit transaction boundaries. The PostgreSQL unit of
work implements the application port for individual postings and transfers. Its
transaction groups account changes with the corresponding history write. Reversal
also has an explicit PostgreSQL transaction. Activity 104 tested rollback,
concurrent competing transfers, reconciliation, corrupted currency metadata and
encrypted recovery against synthetic databases. These invariants should remain
covered when changing dependency wiring.

## Findings and refactoring order

| Priority | Finding | Evidence and effect | Follow-up |
| --- | --- | --- | --- |
| 1 | Production composition is spread across CLI commands. | 25 of 35 input-adapter files import the output-adapter layer. `FinanceCli` registers commands, while `AccountCommands.dataSource` builds the PostgreSQL data source, and commands such as `TransferCliCommand` and `JournalReconcileCliCommand` wire concrete dependencies. Command tests can inject some collaborators, but replacing persistence requires changes across commands. | In activity 107, start with a small vertical slice. Move production wiring into a composition entry point and inject collaborators. Preserve lazy database access for help/version and keep existing CLI options, output and exit codes. |
| 2 | CSV import coordinates a financial use case in the CLI. | `ImportCsvCliCommand` loads accounts and categories, builds the batch and calls the concrete `PostgreSqlFinancialUnitOfWork.recordExternalBatch`; the application unit-of-work interface exposes individual postings and transfers. | Give the batch use case an application boundary as a separate slice. Keep CSV parsing in the input adapter and preserve duplicate rejection, optimistic conflict handling and all-or-nothing writes. |
| 3 | Recovery instructions can be read as a full journal verification. | The [incident guide](../security/incident-recovery.md) calls for `journal verify`. The packaged help and command confirm that it verifies a single page, with a default of 50 operations and a maximum of 200. | Clarify page coverage in the guide. If an exhaustive verification mode is added, test with an inconsistency beyond the first page. |
| 4 | The dependency rule is documented and was checked for this audit. | Maven enforces dependency convergence, which checks dependency versions. The current build has no automated architecture assertion for the source or bytecode layer directions. | Consider a small automated guard after establishing the refactoring boundary. Keep the checks focused on actual dependency directions. |

## Verification and limits

- Inspected source import directions and checked the compiled dependency edges with
  `jdeps`. The check covers visible static references.
- Checked `journal verify --help` from the executable JAR.
- Ran `mvnw.cmd -o -Pintegration -Dit.test=DistributionLicensesIT verify` for the
  unit suite, distribution check and enabled quality gates. The complete live
  PostgreSQL suite was last exercised in activity 104; this audit makes no runtime
  changes.
- Deployment conditions such as production PostgreSQL roles, TLS and restore
  cutover remain outside the audit's test environment.
