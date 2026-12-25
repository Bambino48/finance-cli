# FinanceCLI threat model

- Reviewed baseline: FinanceCLI 0.2.0 on PostgreSQL
- Scope: activity 91, local CLI, database, files and release supply chain

## Architecture and protected assets

FinanceCLI is a Java 25 CLI for a single local operator. Picocli handles inputs and invokes
domain and application operations. JDBC adapters store accounts, balances, history and exchange
evidence in PostgreSQL. Flyway applies and validates migrations. Journal and reconciliation read
the persisted history, including linked compensations. The CLI ships as an executable JAR and
exchanges data through local CSV imports and CSV or JSON exports.

Protect database credentials and financial data, the integrity and traceability of posted
operations, the provenance of the executable and the ability to restore data. The CLI runs
with the caller's OS access and the configured database role. There are no separate CLI tenant
identities. An operator allowed to invoke reversal can compensate an eligible operation.

## Actors and assumptions

- An untrusted data producer can control the content of a file an operator selects for import.
- Another local user can access shared files or directories only to the extent allowed by the
  host filesystem. Use an operator-controlled directory for imports and exports.
- An actor able to modify a dependency, CI action or distributed archive can affect downstream
  operators. The build and publication workflow carries separate authority from ordinary CLI use.
- PostgreSQL administration, OS administration and the invoking user account are trusted. A
  compromise at these layers can expose or modify financial data beyond the CLI's controls.
- The supported CLI connection profile targets IPv4 loopback. Host and schema are fixed in the
  CLI adapter. Loopback does not authenticate the PostgreSQL process or encrypt stored data.

## Trust boundaries and scenarios

| Boundary | Risk and invariant | Effective control and evidence | Residual exposure |
| --- | --- | --- | --- |
| Shell input and process environment | Configuration and financial arguments must reach their intended consumer without disclosure in error output. | The datasource reads named environment variables, targets 127.0.0.1 and the financecli schema, and sets timeouts. The CLI emits stable, redacted diagnostics. See `AccountCommands.dataSource` and `CliErrors`. | The OS controls access to the environment. Normal command output is financial data. Treat redirected output and shell history as sensitive. |
| Imported CSV and transaction matching | Invalid, oversized or duplicate input must not produce partial posting. | `TransactionCsvImport` requires a regular file, strict UTF-8, a fixed header and bounds of 1 MiB and 1,000 rows. The unit of work rejects duplicate postings and commits the batch atomically. Matching is read-only. | The operator chooses the file and must independently assess its origin and accuracy. |
| CLI and PostgreSQL | Concurrent writes, failures and retries must preserve balances and history. | Parameterized statements bind business values. Transaction matching binds the CSV batch as JSON to a fixed, typed query. The transaction search sort selects one of four fixed SQL expressions. Unique constraints, optimistic versions, ordered account locks and database transactions govern writes. See `PostgreSqlFinancialUnitOfWork` and `PostgreSqlOperationReversal`. | A privileged database writer can bypass CLI rules. Reconciliation compares stored balances with projected journal movements and reports discrepancies. |
| Exchange and compensation | A transfer must retain both amounts and its conversion evidence. A reversal must preserve identity and use original postings. | V006 stores both amounts and rate evidence. V007 projects original exchange history. The journal balances each currency, and PostgreSQL tests cover rollback and concurrent reversal retries. | The operator supplies the exchange rate and rounding. FinanceCLI does not authenticate market quotes. |
| Exports and terminal | Output can carry confidential records or be interpreted by another application. | `PrivateExportFile` restricts output permissions before writing content and publishes through a new link. `ExportCliCommand` limits rows. The CSV writer neutralizes formula prefixes. Domain validators reject control characters in relevant text fields. | Parent directory ownership, platform permission behavior and downstream spreadsheet handling remain deployment concerns. The local permission audit follows in activity 92. |
| Migration and database administration | Schema changes and privileged roles can affect all stored accounts. | `init` runs Flyway and validates migration history. PostgreSQL integration exercises a role without superuser, role creation or database creation privileges. | Migration DDL requires ownership or delegated permissions. Separation of migration and routine roles is an operational decision. |
| Backups and recovery | Lost, exposed or corrupt backups threaten confidentiality and recovery. | The backup command streams the financecli schema through GnuPG and publishes a private encrypted file after both tools succeed. | Backup confidentiality, retention, permissions and recoverability remain open. |
| Build and release | Substituted sources or artifacts can affect every installation. | The hosted workflow pins actions and uses read-only permissions. The 0.2.0 audit records the OSV review and verifies the ZIP against its SHA-256 sidecar. | The digest detects byte changes against a trusted reference. An independently authenticated signature and continuous dependency review have not been established. |

## Validation and follow-up

The execution evidence includes datasource configuration and redaction tests, private export and
bounded CSV tests, and PostgreSQL tests for rollback, replay, compensation and reconciliation.
TLS identity, separation of migration privileges, real-machine permission reviews and backup
restoration are outside this activity's execution evidence. Track the remaining issues in the
[risk register](risk-register.md). This document models plausible scenarios and records observed
controls. It does not assert exploitability of the open scenarios.
