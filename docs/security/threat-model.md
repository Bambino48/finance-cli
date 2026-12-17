# Persistence threat model

- Revision date: 2026-12-17
- Scope revision: PostgreSQL relational persistence baseline for Version 2

## Scope and assets

The initial scope covers the local CLI process, configuration, financial database, imports, exports, backups, logs and build pipeline. Primary assets are transaction records, balances, account metadata, integrity of calculations and recoverability of data.

## Trust boundaries

- User and shell input entering the CLI.
- Imported files entering the application.
- Domain operations crossing into persistence.
- JDBC traffic crossing the process-to-PostgreSQL network boundary.
- Credentials, server storage, dumps and backups crossing operating-system and database-administration boundaries.
- Reports and exports opened by terminals or spreadsheet software.
- Dependencies and CI actions entering the build.

## Initial threats and controls

| Threat | Initial control or required treatment |
|---|---|
| SQL injection | Parameterized statements only |
| Partial financial operation | Explicit ACID transaction boundaries |
| Path traversal | Normalize, constrain and validate paths |
| CSV formula injection | Neutralize dangerous leading characters on export |
| Terminal escape injection | Remove or encode control sequences |
| Duplicate operation | Idempotency keys and database constraints where applicable |
| Confidential data in Git | Ignore operational data; scan staged content and history |
| Confidential data in logs | Structured minimal logs without sensitive values |
| Corrupted backup | Integrity metadata plus tested restore procedure |
| Resource exhaustion | Bound input size, row count and report ranges |
| Vulnerable dependency | Pin versions, scan dependencies and generate an SBOM |
| Build compromise | Pin CI actions and verify distributed artifacts |
| Invalid persisted monetary type or range | Use PostgreSQL `BIGINT`, check constraints and exact minor-unit conversion |
| Monetary overflow | Convert exactly and check signed 64-bit range before every SQL write |
| Stale balance or lost update | Lock account rows in canonical order; use versions and affected-row checks |
| Credential theft | Load secrets from an external source; never log them or accept them as CLI arguments |
| Server impersonation or network disclosure | Require verified TLS outside the explicit loopback development profile |
| Excessive database privilege | Use a dedicated least-privilege role and separate migration authority |
| Lock denial of service | Configure bounded lock and statement timeouts; return a typed retryable failure |
| History/balance drift | Commit history and balances together; run reconciliation integration tests |

## Important limitations

- pgJDBC does not provide encryption at rest; PostgreSQL server, dump and backup encryption require operational controls.
- A compromised workstation, database administrator or PostgreSQL server remains able to access financial data.
- The local loopback development profile is not a production security profile.
- No real financial information may be used during development.

The persistence portion was revised during relational design. This model must be revised again before imports, exports, backup and release work.
