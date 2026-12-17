# Flyway dependency review

- Review date: 2026-12-17
- Activity: 39 — PostgreSQL migration baseline
- Outcome: Admitted with immutable-history controls

## Candidate

| Property | Observed value |
|---|---|
| Coordinates | `org.flywaydb:flyway-core:13.15.0` and `org.flywaydb:flyway-database-postgresql:13.15.0` |
| Release status | Current stable version present in Maven Central at review time |
| License | Apache License 2.0 |
| Java baseline | Compatible with the Java 25 project runtime |
| PostgreSQL support | Separate explicit database module, as required by upstream documentation |

The resolved PostgreSQL module also brings Flyway's CockroachDB database module at the same pinned `13.15.0` version. It is an upstream transitive module, not a second selected database or runtime configuration; dependency convergence verifies the single version.

## Decision and controls

Use the open-source Flyway Java API from Maven Central. Do not use the Redgate Maven plugin or repository. Migration files use validated versioned names, are immutable after publication and are verified against the Flyway schema-history checksum before normal startup continues.

`clean` is disabled, automatic baselining is disabled and the schema and migration location are explicit. Connection credentials remain external configuration and are never stored in migration files.

## Remaining boundary

The current integration environment uses a synthetic schema owner. Production provisioning must separate migration authority from the lower-privilege runtime role and must test verified TLS before release.

## Sources reviewed

- [Flyway Core on Maven Central](https://central.sonatype.com/artifact/org.flywaydb/flyway-core/13.15.0)
- [Flyway PostgreSQL documentation](https://documentation.red-gate.com/flyway/reference/database-driver-reference/postgresql-database)
- [Flyway releases](https://github.com/flyway/flyway/releases)
