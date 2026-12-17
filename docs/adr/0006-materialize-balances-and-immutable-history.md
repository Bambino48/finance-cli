# ADR-0006: Materialize balances alongside immutable financial history

- Status: Accepted
- Date: 2026-12-16

## Context

Account loading is frequent, while recomputing every balance from all historical income, expense and transfer records grows without bound. Storing only a mutable balance would lose the evidence needed for history, reconciliation and future accounting migration.

## Decision

Store the current account balance as `accounts.balance_minor` and store every posted external transaction and transfer as an immutable history row. The balance and its history row are written in the same database transaction.

External cash flow is stored in `external_transactions`. Internal movement is stored once in `transfers`, with source and destination account identifiers; it is never duplicated as external income or expense.

Each account has a monotonic `version` used for optimistic conflict detection. Financial history repositories expose insertion and reading only. Version 2 application use cases expose no update or delete operation for posted history.

## Consequences

- Account reads remain constant-time and history remains auditable.
- Failed writes roll back both the balance change and the history row.
- Reconciliation tests must recompute balances from the complete history and compare them with materialized balances.
- Direct database modification can create drift; database privileges, integrity checks and backup policy remain required controls.
- Future double-entry accounting needs a lossless migration from external transaction and transfer rows before the materialized model can be retired or redefined.
