# ADR-0004: Coordinate transfers as atomic application use cases

- Status: Accepted
- Date: 2026-12-16

## Context

A transfer changes two accounts. Treating the debit and credit as independent commands could expose partial state after a persistence failure. Placing every account in one domain aggregate would create an unnecessary global consistency boundary.

## Decision

Model a transfer as one application use case. Validate both account states and both effects before writing, then persist them through one unit-of-work transaction. The source debit and destination credit share one transfer identifier and are excluded from external cash-flow totals.

Version 1 introduced same-currency transfers. [ADR-0009](0009-design-double-entry-ledger.md) documents the cross-currency extension and its stored exchange-rate evidence.

## Consequences

- Persistence adapters must support atomic multi-record commits and rollback.
- A repository method cannot independently commit one side.
- Property tests can assert conservation of total assets.
- Concurrency control must be defined before SQLite implementation.
