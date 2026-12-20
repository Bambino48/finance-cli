# Milestone 03 release readiness

The distribution is a local snapshot suitable for reviewing the reporting and export workflows. Keep the release on hold for the full milestone. The project specification calls for a complete budget, spending, savings and reporting application.

| Area | Verified scope | Gap |
| --- | --- | --- |
| Budgets (56–59) | Persisted monthly budget definitions, CLI creation and listing, exact spending and overspending status | Existing installations must apply V002 |
| Savings (60–62) | Persisted goals and contributions, CLI creation, contribution history and exact progress | Existing installations must apply V003 |
| Recurrence (63–64) | Calendar scheduling, transactional posting and replay protection | No durable rule management or scheduler entry point in the CLI |
| Reports (65–71) | Dashboard, cash flow, monthly and annual views, category spending, period comparison and forecasting | Forecasts assume the baseline daily rate stays constant |
| Exports (72–73) | Bounded CSV and JSON export, owner-only file permissions and refusal to overwrite | Requires an existing directory on a filesystem that supports hard links and POSIX permissions or ACLs |
| Regression tests (74) | Exact arithmetic, sums beyond BIGINT, date boundaries, currency separation and forecast rounding | Hosted CI currently runs the default Maven profile, without PostgreSQL integration |
| Distribution (75) | Executable JAR, migration instructions, license and milestone guide | CLI `init` remains pending. The guide documents the explicit migration procedure |

## Local validation of the initial candidate

- `mvnw.cmd --batch-mode spotless:apply clean verify -Pintegration` passed on Windows with Java 25 and a temporary PostgreSQL 17.11 database. All 254 unit tests and 19 integration tests passed.
- JaCoCo measured 97.19% instruction, 97.73% line and 92.75% branch coverage. Spotless and Checkstyle passed.
- The local ZIP contained the executable JAR, the milestone guide and the project license. The extracted JAR matched the tested JAR by SHA-256 and passed the version, monthly report, CSV and JSON checks against synthetic data.
- The initial ZIP had a local SHA-256 sidecar. Rebuilding regenerates the ZIP under `target/`. The build remains `0.1.0-SNAPSHOT`.

The budget follow-up verified an isolated V001-to-V002 upgrade with a pre-existing account. The balance survived the upgrade and Flyway applied V002 once.

## Release gate

1. Close the CLI and persistence gaps, or obtain explicit approval for a narrower reporting-and-export release.
2. Re-run Java 25 verification with the PostgreSQL integration profile against a fresh isolated database.
3. Verify the final distribution contents, test the extracted JAR and calculate the SHA-256 digest of the final ZIP.
4. Agree on the SemVer release version, then rebuild and verify the versioned archive. Use the changelog's Unreleased section as draft release notes.
5. Obtain explicit authorization before creating the release tag, pushing or publishing the archive and checksum.

The local validation covers Windows and PostgreSQL. It does not certify spreadsheet behavior across applications, hardened endpoint configurations or the full dependency supply chain.
