# Dependency baseline

## Selection policy

Dependencies are added only when used by the current implementation. Each selection considers maintenance, Java compatibility, license, transitive dependencies and known vulnerabilities. Versions are pinned in `pom.xml`.

## Phase C selections

| Component | Version | Scope | License | Rationale |
|---|---:|---|---|---|
| Maven Wrapper | 3.3.4 | Build bootstrap | Apache-2.0 | Reproducible Maven startup; includes path-traversal hardening |
| Maven | 3.10.3 | Build | Apache-2.0 | Current maintained Maven 3 line |
| JUnit Jupiter | 6.1.3 | Test | EPL-2.0 | Stable Java test platform; Java 17+ baseline |
| AssertJ Core | 3.27.7 | Test | Apache-2.0 | Readable behavioral assertions |
| JaCoCo | 0.8.16 | Build/test | EPL-2.0 | Coverage reporting with Java 26 support |
| Spotless Maven | 3.10.2 | Build | Apache-2.0 | Deterministic formatting checks |
| Palantir Java Format | 2.103.0 | Build | Apache-2.0 | Java formatter used through Spotless |
| Checkstyle | 14.5.0 | Build | LGPL-2.1-or-later | Static source checks with Java 25 grammar support |

Maven Compiler, Surefire, Enforcer, Checkstyle and JAR plugins are Apache Maven plugins under Apache-2.0.

## Version 2 review

| Component | Candidate | Outcome | Rationale |
|---|---:|---|---|
| Xerial SQLite JDBC | 3.55.0.0 | Blocked, not introduced | Bundles SQLite 3.55.0 with FTS5; CVE-2026-152923 affects SQLite through 3.55.0 and no corrected stable JDBC release exists as of 2026-12-17 |
| PostgreSQL JDBC | 42.7.15 | Admitted | Current stable pure-Java driver; fixes the security set affecting releases through 42.7.14 and avoids a bundled native database engine |
| Flyway Core and PostgreSQL module | 13.15.0 | Admitted | Current stable Apache-2.0 Java API; PostgreSQL support is explicit and migration checksums fail closed |

The rejected candidate is documented in [the SQLite JDBC security review](../security/sqlite-jdbc-security-review.md). The selected replacement and its remaining controls are documented in [the PostgreSQL JDBC security review](../security/postgresql-jdbc-security-review.md).

## Deliberately deferred

- Picocli: add when the CLI adapter is implemented.
- SQLite JDBC: superseded by ADR-0008; DEP-001 remains an upstream fact but is not reachable from the selected runtime.
- Jackson: add when JSON output is implemented.
- Commons CSV: add when CSV export or import is implemented.
- Mockito: add only if a test cannot remain clear with small fakes.
- Dedicated property-test engine: jqwik 1.10.x still depends on JUnit Platform 1.x while this project uses JUnit 6. Its agent-hostile console output is also unsuitable for automated development. Mathematical properties initially use deterministic, seeded JUnit tests; reassess a compatible engine later.

## Security status

The initial `verify` build validates dependency resolution and convergence. A dedicated vulnerability scanner and CycloneDX SBOM are not yet active. Therefore this document does not claim that dependencies are vulnerability-free. Automated dependency review is required before a public release.

Flyway is used through the `org.flywaydb` open-source Java API artifacts from Maven Central. The Redgate Maven plugin and its separate EULA are not used.

The Maven 3.10.3 distribution URL is pinned with a SHA-256 value derived from an archive whose SHA-512 matched the checksum published by Apache.

## Upgrade policy

- Patch upgrades require tests and a dependency review.
- Major upgrades require compatibility analysis and an ADR when they affect architecture or public behavior.
- No version range or dynamic version is allowed in the build.

## Activity 96 audit logging

SLF4J API and Simple 2.0.20 provide a Java-compatible logging facade and a minimal stderr
backend for opt-in CLI audit events. Both artifacts use the MIT license. The OSV Maven
batch query returned no known advisories for these coordinates during this review.
[SLF4J manual](https://www.slf4j.org/manual.html) · [OSV API](https://google.github.io/osv.dev/api/)

## Activity 109 mutation testing

PIT Maven 1.31.1 and the PIT JUnit bridge 1.2.3 are pinned build plugins under
the opt-in mutation profile. Their packages use Apache License 2.0. Maven
Central supplied the versions. OSV returned no matching advisories for the core
PIT, PIT Maven and JUnit bridge coordinates queried for admission. The review
covers these three coordinates.

[PIT releases](https://github.com/hcoles/pitest) ·
[PIT JUnit bridge](https://github.com/pitest/pitest-junit5-plugin)
