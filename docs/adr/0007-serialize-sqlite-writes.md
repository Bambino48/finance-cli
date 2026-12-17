# ADR-0007: Serialize SQLite financial writes with bounded transactions

- Status: Superseded by ADR-0008
- Date: 2026-12-16

## Context

SQLite permits concurrent readers but only one writer. A read-then-write flow can otherwise use stale account balances, and a transfer must never expose only one updated account. Waiting forever on a locked database is also unacceptable for a CLI.

## Decision

Every financial mutation runs through one application unit of work and one JDBC connection. The SQLite adapter starts the transaction with `BEGIN IMMEDIATE`, reads all affected rows, validates domain rules, inserts immutable history, updates account rows with version predicates, and commits once.

Account updates use `WHERE id = ? AND version = ?` and increment `version`. An affected-row count other than one is a typed concurrency conflict and causes rollback. Transfers update both accounts and insert the transfer row inside the same transaction.

Connections enable and verify foreign keys, use a bounded busy timeout, and restore or close safely after commit or rollback. Exact timeout and journal-mode values will be selected and tested during SQLite configuration activities 37–38.

Writes acquire account rows in canonical identifier order in application code. This does not create row locks in SQLite, but gives deterministic behavior and remains compatible with a future database adapter.

## Consequences

- A writer reserves its SQLite write slot before validating mutable persisted state.
- Readers can remain concurrent when the selected journal mode supports it.
- Lock contention produces a bounded, typed failure instead of an indefinite hang.
- Repository methods never commit independently when called inside a unit of work.
- Integration tests must cover rollback, stale versions, busy timeout behavior and transfer atomicity.
