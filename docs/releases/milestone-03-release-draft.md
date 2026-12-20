# FinanceCLI 0.1.0 — draft release notes

Proposed version: `0.1.0`. The verified local candidate retains `0.1.0-SNAPSHOT` until the release version and publication are authorized.

FinanceCLI is a Java 25 command-line application for managing personal finances in a local PostgreSQL database.

## What's included

- Initialize or upgrade the `financecli` schema with `init`. Flyway applies pending migrations and checks the existing history.
- Create monthly budgets, review posted expenses and display exact amounts over the budget limit.
- Set savings targets, record dated contributions and check progress independently of account balances.
- Store weekly, monthly or annual transaction rules and run due occurrences in batches. A replay skips previously posted occurrences.
- View balances, cash flow, monthly and annual reports, spending categories, period comparisons and forecasts by currency.
- Export transaction history to private CSV or JSON files, with date filters and overwrite protection.

## Installation and upgrade

Extract the distribution ZIP and use Java 25. Provision the local PostgreSQL database and login role, configure the environment as described in the bundled README and run `java -jar finance-cli.jar init`. For an existing installation, run the same command against the provisioned database to apply pending migrations.

Recurring batches run on demand. Exports require a directory on a filesystem that supports hard links and POSIX permissions or ACLs. The packaged workflows were verified locally on Windows with PostgreSQL 17.11.

## Publication attachments

Attach the versioned distribution ZIP and its matching SHA-256 sidecar after rebuilding and verifying the approved release version. Use [the milestone audit](milestone-03-readiness.md) as the release checklist.
