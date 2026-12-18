# Initial security risk register

Likelihood and impact use `Low`, `Medium` and `High`. Residual ratings are provisional until the relevant control is implemented and tested.

| ID | Risk | Likelihood | Impact | Planned control | Current state |
|---|---|---:|---:|---|---|
| SEC-001 | Real financial data committed | Medium | High | Ignore operational files, staged secret/data scan, synthetic fixtures | Partially controlled |
| SEC-002 | SQL injection | Medium | High | Prepared statements, repository integration tests | PostgreSQL repositories use parameterized statements; CLI input boundary remains pending |
| SEC-003 | Partial transfer or balance corruption | Medium | High | Unit of work, ACID transaction, rollback tests | PostgreSQL unit of work, rollback and duplicate-conflict behavior tested |
| SEC-004 | Malicious import exhausts resources | Medium | Medium | Size/row limits, streaming parser, validation | Deferred to import work |
| SEC-005 | CSV formula or terminal control injection | Medium | Medium | Output neutralization and regression tests | Deferred to export/CLI work |
| SEC-006 | Database, dump or credential disclosure | Medium | High | Least-privilege role, secret handling, TLS, server and backup encryption policy | Open operational risk |
| SEC-007 | Corrupt or unusable backup | Medium | High | Integrity digest and restore verification | Deferred to Version 5 |
| SEC-008 | Vulnerable or compromised dependency | Medium | High | Version pinning, dependency review, SBOM, automated scanning | Planned for Phase C/CI |
| SEC-009 | CI action or artifact compromise | Low | High | Pin actions by commit, minimum permissions, artifact checksums | Planned for CI |
| SEC-010 | Sensitive values exposed in logs/errors | Medium | High | Minimal logging, redaction policy, diagnostic-mode tests | Designed, not implemented |
| SEC-011 | Implicit diagnostic text exposes financial or user-entered values | Medium | Medium | Minimal/redacted `toString()` output and regression tests | Domain remediated; future adapters pending |
| SEC-012 | Monetary integer overflow corrupts persisted values | Low | High | PostgreSQL `BIGINT`, check constraints, exact conversion tests | Codec, repository mapping, signed boundaries and database constraints tested |
| SEC-013 | Lock contention, deadlock or stale state causes lost financial updates | Medium | High | Canonical row-lock order, bounded timeouts, optimistic versions, rollback tests | Bounded lock wait, canonical ordering, stale conflicts and rollback tested; live concurrent optimistic conflict remains pending |
| SEC-014 | Vulnerable database driver enters the runtime supply chain | Medium | High | Version pinning, upstream advisory review, checksum/signature verification | pgJDBC 42.7.15 admitted; automation pending |
| SEC-015 | PostgreSQL credential theft or server impersonation | Medium | High | External secret source, no CLI credentials, verified TLS, least-privilege role | Synthetic least-privilege role tested; secret source and TLS pending |

No risk is marked closed before its control has executable evidence.
