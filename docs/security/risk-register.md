# Initial security risk register

Likelihood and impact use `Low`, `Medium` and `High`. Residual ratings are provisional until the relevant control is implemented and tested.

| ID | Risk | Likelihood | Impact | Planned control | Current state |
|---|---|---:|---:|---|---|
| SEC-001 | Real financial data committed | Medium | High | Ignore operational files, staged secret/data scan, synthetic fixtures | Partially controlled |
| SEC-002 | SQL injection | Medium | High | Prepared statements, repository integration tests | Planned for Version 2 |
| SEC-003 | Partial transfer or balance corruption | Medium | High | Unit of work, ACID transaction, rollback tests | Designed, not implemented |
| SEC-004 | Malicious import exhausts resources | Medium | Medium | Size/row limits, streaming parser, validation | Deferred to import work |
| SEC-005 | CSV formula or terminal control injection | Medium | Medium | Output neutralization and regression tests | Deferred to export/CLI work |
| SEC-006 | Unencrypted local database disclosure | Medium | High | File permissions; encryption decision and key model | Open design risk |
| SEC-007 | Corrupt or unusable backup | Medium | High | Integrity digest and restore verification | Deferred to Version 5 |
| SEC-008 | Vulnerable or compromised dependency | Medium | High | Version pinning, dependency review, SBOM, automated scanning | Planned for Phase C/CI |
| SEC-009 | CI action or artifact compromise | Low | High | Pin actions by commit, minimum permissions, artifact checksums | Planned for CI |
| SEC-010 | Sensitive values exposed in logs/errors | Medium | High | Minimal logging, redaction policy, diagnostic-mode tests | Designed, not implemented |

No risk is marked closed before its control has executable evidence.
