# Milestone 03 release readiness

The second audit covers the corrected local candidate. The previously identified budget, savings,
recurrence and initialization gaps are closed for the milestone workflows. The local candidate
remains a snapshot pending release version confirmation and publication authorization.

| Area | Verified scope | Gap |
| --- | --- | --- |
| Budgets (56–59) | Persisted monthly budget definitions, CLI creation and listing, exact spending and overspending status | Monthly budgets |
| Savings (60–62) | Persisted goals and contributions, CLI creation, contribution history and exact progress | Contributions track progress independently of account balances |
| Recurrence (63–64) | Persisted rules, CLI creation and listing, and explicit bounded posting with replay protection | Posting runs on demand |
| Reports (65–71) | Dashboard, cash flow, monthly and annual views, category spending, period comparison and forecasting | Forecasts assume the baseline daily rate stays constant |
| Exports (72–73) | Bounded CSV and JSON export, owner-only file permissions and refusal to overwrite | Requires an existing directory on a filesystem that supports hard links and POSIX permissions or ACLs |
| Regression tests (74) | Exact arithmetic, sums beyond BIGINT, date boundaries, currency separation and forecast rounding | Hosted CI currently runs the default Maven profile, without PostgreSQL integration |
| Distribution (75) | Executable JAR, CLI `init` with Flyway validation, license and milestone guide | PostgreSQL database and login role are provisioned separately |

## Candidate validation

- Rebuilt the candidate from `dfb5733` using `mvnw.cmd --batch-mode clean verify -Pintegration`
  on Windows, Java 25 and PostgreSQL 17.11. All 266 unit tests and 21 PostgreSQL integration tests
  passed. Spotless and Checkstyle passed.
- JaCoCo measured 96.63% instruction, 96.63% line and 93.10% branch coverage.
- The ZIP contained the executable JAR, milestone README and license. The extracted JAR matched
  the tested artifact by SHA-256.
- On a separate empty PostgreSQL database, the extracted CLI applied four migrations on the first
  `init` and zero on the second. It also verified budget overspending, a savings contribution and
  its history, recurring batch replay without duplicate posting, the resulting account balance,
  monthly reporting and both export formats.
- The local snapshot archive and SHA-256 sidecar are in `target/`. The verified snapshot digest is
  `2a48c8621bedddc8be4e7653a7cbb16364783511aafc2cac6943335574efee22`.

## Release gate

1. Confirm the proposed `0.1.0` release version and accept the scope of local validation. Hosted CI currently runs the default Maven profile.
2. Build and verify the approved version on Java 25 with the PostgreSQL integration profile.
3. Test the extracted versioned JAR and generate a fresh SHA-256 sidecar for the final ZIP.
4. Use the [draft release notes](milestone-03-release-draft.md) and obtain explicit authorization before creating the release tag, pushing or publishing the ZIP and checksum.

The local validation covers Windows and PostgreSQL. It does not certify spreadsheet behavior across applications, hardened endpoint configurations or the full dependency supply chain.
