# Security risk register

Likelihood and impact use `Low`, `Medium` and `High`. Residual ratings are provisional until the relevant control is implemented and tested.

| ID | Risk | Likelihood | Impact | Planned control | Current state |
|---|---|---:|---:|---|---|
| SEC-001 | Real financial data committed | Medium | High | Ignore operational files, staged secret/data scan, synthetic fixtures | Partially controlled |
| SEC-002 | SQL injection | Medium | High | Prepared statements, repository integration tests | Parameterized repository queries, a fixed typed batch match, allowlisted search ordering and literal-text regression tests |
| SEC-003 | Partial transfer or balance corruption | Medium | High | Unit of work, ACID transaction, rollback tests | PostgreSQL unit of work, rollback, duplicate conflicts and history-to-balance reconciliation tested |
| SEC-004 | Malicious import exhausts resources | Medium | Medium | Size/row limits, streaming parser, validation | Import and matching enforce input size and row limits |
| SEC-005 | CSV formula or terminal control injection | Medium | Medium | Output neutralization and regression tests | CSV prefix neutralization and terminal field rendering share a control-character policy; spreadsheet behavior after re-saving remains outside CLI control |
| SEC-006 | Database, dump or credential disclosure | Medium | High | Least-privilege role, secret handling, TLS, server and backup encryption policy | Open operational risk |
| SEC-007 | Corrupt or unusable backup | Medium | High | Integrity digest and restore verification | Encrypted archive validation and isolated transactional recovery; operational cutover requires validation |
| SEC-008 | Vulnerable or compromised dependency | Medium | High | Version pinning, dependency review, SBOM, automated scanning | Version pinning and the [Milestone 5 OSV review](dependency-review.md) are documented; continuous scanning and SBOM remain open |
| SEC-009 | CI action or artifact compromise | Low | High | Pin actions by commit, minimum permissions, artifact checksums | Pinned actions and artifact checksum verified; independent artifact signing remains open |
| SEC-010 | Sensitive values exposed in logs/errors | Medium | High | Minimal logging, redaction policy, diagnostic-mode tests | Redacted CLI diagnostics and opt-in audit events; collector access and retention remain operational risks |
| SEC-011 | Implicit diagnostic text exposes financial or user-entered values | Medium | Medium | Minimal/redacted `toString()` output and regression tests | Domain remediated; future adapters pending |
| SEC-012 | Monetary integer overflow corrupts persisted values | Low | High | PostgreSQL `BIGINT`, check constraints, exact conversion tests | Codec, repository mapping, signed boundaries and database constraints tested |
| SEC-013 | Lock contention, deadlock or stale state causes lost financial updates | Medium | High | Canonical row-lock order, bounded timeouts, optimistic versions, rollback tests | Bounded lock wait, canonical ordering, stale rollback and live concurrent optimistic conflict tested |
| SEC-014 | Vulnerable database driver enters the runtime supply chain | Medium | High | Version pinning, upstream advisory review, checksum/signature verification | pgJDBC 42.7.15 and embedded components reviewed for 0.2.0; recurring automation remains open |
| SEC-015 | PostgreSQL credential theft or server impersonation | Medium | High | External secret source, no CLI credentials, verified TLS, least-privilege role | Synthetic least-privilege role tested; secret source and TLS pending |

No risk is marked closed before its control has executable evidence.
