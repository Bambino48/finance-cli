# ADR-0001: Use a pragmatic hexagonal architecture

- Status: Accepted
- Date: 2026-12-16

## Context

FinanceCLI must protect financial invariants while evolving from an in-memory core to a persistent CLI with imports, exports, backups and reports. Framework and database concerns must not define the domain model.

## Decision

Use ports and adapters around a framework-independent domain and application layer. Create abstractions only at real boundaries and only when an implemented use case requires them.

## Consequences

- Financial rules can be tested without Picocli or SQLite.
- Persistence and output formats can evolve independently.
- More mapping code may be required at boundaries.
- Excessive interfaces and empty layers must be actively avoided.
