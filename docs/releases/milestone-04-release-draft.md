# FinanceCLI 0.2.0 — draft release notes

The approved release version is `0.2.0`. These notes are prepared for publication once authorized.

FinanceCLI is a Java 25 command-line application for managing personal finances on PostgreSQL.

## Highlights

- Review the double-entry journal, check debit and credit totals by currency, reconcile balances
  and correct posted operations with linked compensating entries.
- Import validated CSV batches atomically, reject exact duplicates and match CSV lines against
  active transaction history.
- Configure the default currency and preview explicit conversions with ISO currency precision.
- Transfer funds between currencies with a specified rate and rounding mode, and browse the exact
  rates used by posted transfers even after reversal.

## Upgrade

Extract the final ZIP on a machine with Java 25. Follow the included README to configure local
PostgreSQL, then run `java -jar finance-cli.jar init`. Flyway validates the migration history
and applies V005 through V007 to a database initialized by 0.1.0. Run `journal reconcile`
after upgrading to compare account balances with the projected journal.

## Publication checklist

Confirm the release commit corresponds to the verified 0.2.0 build. If the release source
changes, rebuild and reverify the artifacts. Once explicitly authorized, attach
`finance-cli-0.2.0-distribution.zip` and `finance-cli-0.2.0-distribution.zip.sha256` to the release. Keep the release notes and tag aligned with the final
artifact version.
