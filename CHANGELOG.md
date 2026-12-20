# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project intends to follow [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Added

- Initial repository governance, requirements, architecture and security documentation.
- Exact immutable `Money` value object with ISO currency precision and explicit rounding.
- Blocking JaCoCo coverage thresholds and deterministic monetary property tests.
- Immutable single-currency accounts with a no-overdraft policy.
- Typed account/category identifiers, validated names and income/expense categories.
- Immutable income and expense transactions with bounded terminal-safe descriptions.
- Exact account balance application with account, category, currency and overdraft validation.
- Atomic same-currency transfer calculations that preserve total assets and keep external cash flow unchanged.
- Redacted diagnostic representations for balances, monetary values, names and transaction descriptions.
- Version 2 relational model and persistence ADRs for exact minor-unit storage, immutable history and SQLite write coordination.
- PostgreSQL JDBC 42.7.15 persistence baseline and architecture decision replacing the blocked SQLite runtime.
- Opt-in PostgreSQL integration profile covering restricted roles, native types, rollback and bounded row-lock waits.
- Flyway-managed initial PostgreSQL schema with immutable checksum validation, financial constraints and query-driven indexes.
- CLI initialization and upgrades for a configured PostgreSQL database via `init`.
- PostgreSQL account and category repositories with exact domain mapping and named-constraint conflict translation.
- Atomic PostgreSQL financial unit of work with canonical row locking, optimistic versions and immutable history.
- Persistence-neutral exact minor-unit money codec with typed capacity and metadata failures.
- Persistence-neutral repository and financial unit-of-work ports with executable atomicity contracts.
- Persistence-neutral account and category creation use cases with injected typed identifiers and precise conflict translation.
- Atomic income, expense and internal-transfer application services with injected clocks and typed identifiers.
- Bounded deterministic account pages and unified transaction-history search with explicit transfer-side classification.
- PostgreSQL query repositories for ordered account pages and filtered unified external/transfer history.
- Executable PostgreSQL constraint catalog, cross-entity integrity and history-index plan verification.
- PostgreSQL balance-reconciliation and live concurrent optimistic-conflict integration evidence.
- Budget periods, PostgreSQL spending totals by category and currency, and exact overspending alerts.
- Persisted monthly budget definitions and CLI commands to create, list and check budgets.
- Savings goals and dated contributions with exact collected and remaining amounts.
- PostgreSQL persistence and CLI commands for savings goals, dated contributions and progress.
- Calendar-anchored recurrence scheduling and idempotent PostgreSQL posting of due transactions.
- PostgreSQL rule persistence and CLI commands to create, list and run bounded batches for recurring transactions.
- CLI dashboard, cash flow, monthly and annual reports, category spending, period comparisons and deterministic forecasts.
- Private CSV and JSON exports for account history, with inclusive date filters and a 10,000-entry limit.
- Regression tests for aggregates beyond BIGINT, overlapping periods and exact forecast rounding.

### Changed

- Validated the complete in-memory engine quality gate on Eclipse Temurin OpenJDK 25 LTS.
- Scoped the `out` build-directory ignore rule to the repository root so `adapter.out` source packages remain trackable.
- Updated the distribution guide for the third milestone snapshot.

### Security

- Deferred SQLite JDBC admission because the latest stable artifact bundles an engine affected by CVE-2026-152923.
- Closed DEP-001 as not applicable after selecting PostgreSQL; the upstream SQLite vulnerability is not claimed fixed.
- Restricted exports to the file owner, refused overwrites and neutralized spreadsheet formula prefixes in CSV descriptions.
