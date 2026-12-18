# PostgreSQL JDBC dependency review

- Review date: 2026-12-17
- Activity: 37 — JDBC persistence baseline
- Outcome: Admitted with configuration controls

## Candidate

| Property | Observed value |
|---|---|
| Coordinates | `org.postgresql:postgresql:42.7.15` |
| Release status | Latest stable pgJDBC release and latest version listed by Maven Central at review time |
| License | BSD 2-Clause |
| Driver type | Pure-Java JDBC Type 4 driver; no bundled native database engine |
| Java compatibility | Java 8 or later; exercised by this project on Java 25 |

## Security disposition

Release 42.7.15 fixes the security advisories affecting versions through 42.7.14, including SQL parsing and connection-state issues. The version is pinned because earlier releases are not acceptable substitutes. Automated scanners may temporarily under-report the November 2026 advisories because ecosystem metadata was incomplete at review time; upstream release notes remain part of the admission evidence.

The driver does not make a connection secure by itself. FinanceCLI must use prepared statements, keep connection properties out of untrusted input, verify server identity outside the explicit loopback development profile, and close a connection after protocol or transaction failure.

## Validation boundary

The default build verifies Maven convergence and JDBC service loading without opening a network connection. The opt-in integration profile additionally proves restricted-role connectivity, the dedicated schema, signed 64-bit round trips, rollback, bounded row-lock waiting, executable schema constraints, balance reconciliation and concurrent optimistic-version conflicts against isolated PostgreSQL 17.11. Verified TLS remains an operational requirement before a non-loopback deployment.

## Sources reviewed

- [pgJDBC 42.7.15 release](https://github.com/pgjdbc/pgjdbc/releases/tag/REL42.7.15)
- [Maven Central artifact](https://central.sonatype.com/artifact/org.postgresql/postgresql/42.7.15)
- [pgJDBC security advisories](https://github.com/pgjdbc/pgjdbc/security/advisories)
- [pgJDBC security guidance](https://jdbc.postgresql.org/security/)
