# Milestone 04 release readiness

The approved release version is `0.2.0`. The release artifacts are built locally from the
working tree on `feat/cross-currency-transfers`.

| Area | Audit result |
| --- | --- |
| Ledger and reconciliation (76–82) | Journal projects stored operations, balances debits and credits by currency and reconciles asset balances. Compensations link to the original entry. An unfunded reversal rolls back. |
| CSV and matching (83–85) | Validated UTF-8 import is bounded and atomic. Replays and batch duplicates are rejected. Matching distinguishes unique, missing and ambiguous results. |
| Currency and exchange history (86–88) | Explicit rate and rounding, atomic two-amount posting, clearing entries per currency and exact historical evidence retained after reversal. |
| Accounting invariants (89) | 1,200 generated cases verify currency balance and original amounts in compensation. PostgreSQL tests check rollback and exactly one compensation under a concurrent retry. |
| PostgreSQL compatibility | V001 through V004 are unchanged from the local `v0.1.0` tag. The extracted candidate upgrades that tagged build with V005 through V007. Existing transfer identifiers and balances survive the upgrade and reconcile. |

## Verification

- `mvnw.cmd --batch-mode clean verify -Pintegration` passed with Java 25 and PostgreSQL 18.7.
  There were 314 unit tests and 26 integration tests, with zero failures or skips. JaCoCo reported
  95.70% instruction, 95.75% line and 92.31% branch coverage. Spotless and Checkstyle passed.
- A targeted local scan of the milestone changes found zero operational data files and no
  matches for the selected secret patterns. This was a pattern scan. The packaged JAR
  contains PostgreSQL migrations and does not bundle the Xerial SQLite JDBC driver associated
  with DEP-001.
- The first package retained one of three distinct Commons `NOTICE.txt` resources. The
  assembly now appends those resources into the fat JAR.

## Prior candidate verification

- `finance-cli-0.2.0-rc.1-distribution.zip` contains the executable JAR, the milestone guide
  and LICENSE. After rebuilding with the notice fix, the extracted JAR matched the current
  build output, retained all three Commons notices, and contained the same class and migration
  bytes as the integration-tested build. The default Maven verification passed again.
- Fresh installation smoke verified offline version and help, seven migrations on first init
  and zero on replay, CSV import and duplicate rejection, matching, a EUR-to-XOF transfer,
  reversal, exchange history and reconciliation.
- Upgrade smoke used the old JAR built from the local `v0.1.0` tag. The candidate applied three
  migrations, applied zero on replay, preserved a posted transfer and both balances, then
  reversed the legacy transfer and reconciled with zero discrepancies.
- The SHA-256 recorded for the prior candidate archive was `29166c32c0d70984b66d3b796c284a8f339c9b27c1b865c22763b350fa512d3f`.

## Automated dependency review for 0.2.0

On 2026-12-23, the OSV batch API returned completed results for the 21 direct and transitive
Maven dependencies resolved by `dependency:list`, including test scope, and four components
identified in pgJDBC's embedded third-party notices. OSV returned no advisory for the 21
resolved dependencies and reported the same advisory for the embedded
`com.ongres.scram:scram-client` and `com.ongres.scram:scram-common` at 3.2.
[OSV batch API](https://google.github.io/osv.dev/api/), [GHSA-p9jg-fcr6-3mhf](https://github.com/advisories/GHSA-p9jg-fcr6-3mhf)

Both raw matches remain in the JSON report. FinanceCLI uses these components through
pgJDBC 42.7.15. The driver's corresponding advisory identifies 42.7.12 as the first
patched release and states that pgJDBC enforces the protection independently of its embedded
SCRAM version. The two matches are treated as covered by the driver's fix for the
FinanceCLI runtime. The review is based on package versions and the vendor advisory.
The test fixture uses local PostgreSQL with SCRAM authentication. It does not exercise TLS channel binding.
[pgJDBC advisory](https://github.com/pgjdbc/pgjdbc/security/advisories/GHSA-j92g-9f8w-j867)

The automated scope covers the resolved application and test libraries plus the four embedded
pgJDBC components. Build plugins, Java and the PostgreSQL server are outside this scan.

## Verified 0.2.0 distribution

- `mvnw.cmd --batch-mode clean verify -Pintegration` passed again on 0.2.0 with 314 unit
  tests, 26 PostgreSQL 18.7 integration tests, and the coverage, formatting and style checks.
- The extracted JAR reported `FinanceCLI 0.2.0`, matched the Maven-built executable by
  SHA-256 and included the merged dependency notices. Both fresh installation and upgrade
  from the local `v0.1.0` tag passed with zero reconciliation differences.
- Local files under `target/` are `finance-cli-0.2.0-distribution.zip`, its `.sha256`
  sidecar and `finance-cli-0.2.0-osv-report.json`.
- The independently verified ZIP digest is
  `04a37249c8f349b98f527e1a8ad95e5d6538de89ad48e9b13a32e471c196066f`.

## Before publication

- Confirm the release commit matches the verified source and obtain authorization for the tag,
  push and release. Rebuild and reverify if source or packaging changes.
- Hosted CI runs the default Maven profile. PostgreSQL 18.7 verification was performed locally.
- For a database with legacy balances lacking supporting operations, investigate any
  differences shown by `journal reconcile` after migration.

Use the [draft release notes](milestone-04-release-draft.md) and the
[bundled guide](milestone-04-distribution.md).
