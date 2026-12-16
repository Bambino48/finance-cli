# Initial threat model

## Scope and assets

The initial scope covers the local CLI process, configuration, financial database, imports, exports, backups, logs and build pipeline. Primary assets are transaction records, balances, account metadata, integrity of calculations and recoverability of data.

## Trust boundaries

- User and shell input entering the CLI.
- Imported files entering the application.
- Domain operations crossing into persistence.
- Database and backup files crossing the local filesystem boundary.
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

## Important limitations

- SQLite is not encrypted by default.
- Local administrator compromise is not prevented by application-level file permissions.
- Encryption at rest and key management remain an explicit future design decision.
- No real financial information may be used during development.

This model will be revised before persistence, imports, exports, backup and release work.
