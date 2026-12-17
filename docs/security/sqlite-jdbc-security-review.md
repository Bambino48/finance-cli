# SQLite JDBC dependency review

- Review date: 2026-12-17
- Activity: 37 — SQLite JDBC baseline
- Outcome: Blocked; no dependency introduced; superseded by ADR-0008

## Candidate

| Property | Observed value |
|---|---|
| Coordinates | `org.xerial:sqlite-jdbc:3.55.0.0` |
| Release status | Latest stable Xerial release and latest version listed by Maven Central at review time |
| Bundled engine | SQLite 3.55.0 |
| License | Apache License 2.0 |
| Java baseline | Compiled for Java 8 with a Java 9 multi-release layer; compatible in principle with the Java 25 target |
| Native scope | Default artifact bundles native libraries for Windows, macOS, Linux and FreeBSD |
| Relevant feature | The bundled native build enables FTS5 |

The candidate otherwise fits the local, cross-platform JDBC requirement. Version 3.55.0.0 also contains relevant 64-bit integer fixes, so selecting an older release would be a regression rather than a safe workaround.

## Blocking finding

### DEP-001 — Bundled SQLite is affected by CVE-2026-152923

- Status: Open upstream; no longer blocks FinanceCLI after PostgreSQL selection
- Affected engine: SQLite through 3.55.0
- Candidate exposure: Xerial 3.55.0.0 bundles SQLite 3.55.0 and enables FTS5
- Reported impact: an attacker able to execute crafted FTS5 SQL can read stale heap contents or crash the process through a use-after-free
- Publication date: 2026-12-16

FinanceCLI does not plan to expose raw SQL or use FTS5 in Version 2. That reduces reachability but does not remove the vulnerable native code from the distributed application. A replaced or crafted local database is also part of the persistence threat boundary. The project therefore does not accept the candidate while a stable corrected artifact is unavailable.

## Decision

Do not add `sqlite-jdbc` to `pom.xml`, do not download or pin a snapshot, and do not build an unofficial native binary. Those alternatives would weaken reproducibility and supply-chain verification.

The original SQLite path remains inadmissible until a stable Maven Central release bundles the upstream fix. ADR-0008 selects PostgreSQL instead, so Activity 37 can continue without introducing SQLite. This is not a claim that the upstream vulnerability is fixed: no SQLite driver or database exists in the project.

## Admission criteria for the next review

1. A stable Xerial release is present in Maven Central and bundles a SQLite revision containing the upstream fix.
2. The release checksum/signature and Apache-2.0 metadata are verified.
3. Java 25 startup and JDBC service loading pass on the supported operating-system baseline.
4. The resolved dependency tree converges and contains no unexplained runtime dependency.
5. A memory-only smoke test verifies the exact engine version, `STRICT` table support and signed 64-bit integer round trips.
6. Known-vulnerability sources are checked again on the review date; any remaining finding receives an explicit treatment before admission.

## Sources reviewed

- [Xerial releases](https://github.com/xerial/sqlite-jdbc/releases)
- [Xerial project and packaging documentation](https://github.com/xerial/sqlite-jdbc)
- [Xerial compiled feature documentation](https://github.com/xerial/sqlite-jdbc/blob/master/USAGE.md)
- [Xerial license](https://github.com/xerial/sqlite-jdbc/blob/master/LICENSE)
- [Maven Central versions](https://central.sonatype.com/artifact/org.xerial/sqlite-jdbc/versions)
- [CVE-2026-152923 record](https://osv.dev/vulnerability/DHI-f555-3uf7-lhsj-5ofu)
- [SQLite upstream fix](https://sqlite.org/src/info/c4b3ee0d69)
