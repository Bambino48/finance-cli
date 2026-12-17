# ADR-0008: Adopt PostgreSQL for relational persistence

- Status: Accepted
- Date: 2026-12-17

## Context

Version 2 requires a maintained JDBC database with exact 64-bit integer storage, foreign keys and atomic multi-row transactions. The reviewed Xerial SQLite candidate cannot pass the dependency gate because its bundled native engine is affected by CVE-2026-152923 and no corrected stable artifact is available.

Waiting indefinitely blocks the persistence milestone. Admitting a known-vulnerable native library or an unofficial build would weaken the project's supply-chain baseline.

## Decision

Use PostgreSQL through the pure-Java pgJDBC driver, pinned to `org.postgresql:postgresql:42.7.15`. Version 42.7.15 is the first release that fixes the November 2026 security set affecting versions through 42.7.14.

PostgreSQL UUID, `BIGINT`, `DATE` and `TIMESTAMPTZ` types replace SQLite text and integer storage conventions where appropriate. Financial mutations use explicit JDBC transactions, prepared statements and optimistic account versions. Rows touched by a multi-account operation are locked in canonical identifier order with `SELECT ... FOR UPDATE` to reduce deadlock risk.

Connection details come from external configuration. Credentials are never accepted as command-line arguments, committed to Git or included in logs. Production-like connections must authenticate the server with TLS; an explicit local-development profile may use loopback without TLS.

This decision supersedes ADR-0007 and the SQLite-specific portions of earlier persistence documents. ADR-0005 and ADR-0006 remain valid apart from their references to SQLite transactions or local database files.

## Consequences

- DEP-001 no longer blocks Version 2 because the affected SQLite dependency is outside the selected runtime. The upstream SQLite vulnerability is not claimed fixed.
- FinanceCLI now requires a reachable PostgreSQL service, database, user and schema migration step; it is no longer a single-file, serverless CLI deployment.
- Database integration tests require an isolated PostgreSQL instance and cannot be replaced by driver-loading tests.
- Network authentication, TLS configuration, credential protection, least-privilege roles and server backup operations enter the threat model.
- PostgreSQL row locking supports concurrent writers, while version predicates remain the final lost-update check.
