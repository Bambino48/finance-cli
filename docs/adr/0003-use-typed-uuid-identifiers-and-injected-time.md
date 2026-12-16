# ADR-0003: Use typed UUID identifiers and injected time

- Status: Accepted
- Date: 2026-12-16

## Context

Domain entities need stable identifiers that work before and after SQLite persistence. Tests also require deterministic identifiers and timestamps.

## Decision

Use distinct immutable identifier types wrapping UUID values. Generate them through an application port. Inject `java.time.Clock` for current timestamps, record audit time as `Instant`, and keep the user-facing financial date as `LocalDate`.

## Consequences

- IDs can be generated without a database round trip.
- Typed wrappers prevent passing an account ID where a transaction ID is expected.
- Tests can supply deterministic clocks and identifiers.
- UUID storage format and indexing strategy remain a persistence-adapter decision.
