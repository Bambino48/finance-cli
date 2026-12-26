# Architecture overview

FinanceCLI uses a pragmatic hexagonal architecture.

```mermaid
flowchart TB
    User[User or script] --> CLI[Picocli driving adapter]
    CLI --> InPorts[Input ports]
    InPorts --> App[Application services]
    App --> Domain[Domain model and rules]
    App --> OutPorts[Output ports]
    OutPorts --> PostgreSQL[PostgreSQL adapter]
    OutPorts --> Files[File and backup adapters]
    OutPorts --> Reports[Report adapters]
```

## Package boundaries

```text
io.github.bambino48.financecli
├── domain
│   ├── model
│   ├── service
│   └── exception
├── application
│   ├── port.in
│   ├── port.out
│   └── service
├── adapter
│   ├── in.cli
│   └── out.persistence
└── bootstrap
```

The domain owns financial rules and has no dependency on adapters. Application services coordinate use cases through ports. Adapters translate external protocols and storage mechanisms. The CLI command registry assembles the command tree. The bootstrap package owns PostgreSQL configuration and production factories for the refactored use cases.

This is a direction, not permission to create empty layers or speculative abstractions. Packages are added only when working code needs them.

The Version 2 persistence design is documented in the [relational model](../database/relational-model.md). Exact monetary storage and history consistency are governed by ADR-0005 and ADR-0006; PostgreSQL adoption and concurrency are governed by ADR-0008, which supersedes ADR-0007.

## CLI composition and CSV imports

The registry injects the import, transfer, reconciliation and reporting collaborators
without opening a database connection during command registration. Remaining commands
use the shared PostgreSQL configuration and retain their existing local wiring.

CSV decoding, size limits and input errors stay in the CLI. The application resolves
the versioned account and typed categories, constructs the ordered postings with one
recording instant, and submits them through the batch writer port. The PostgreSQL
adapter keeps the lock, duplicate checks, inserts and balance update in a single
transaction. See the [architecture audit](milestone-06-audit.md) for the original
findings and follow-up scope.
