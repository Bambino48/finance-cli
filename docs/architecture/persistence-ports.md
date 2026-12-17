# Persistence port contracts

## Purpose

These application-layer ports define the behavior needed by financial use cases without selecting JDBC, SQL or a database driver. They preserve the dependency direction established by ADR-0001 and the atomicity decisions in ADR-0004, ADR-0006 and ADR-0007.

## Account repository

`AccountRepository` supports:

- loading an account together with its non-negative optimistic version;
- atomically creating an account only when both its identifier and normalized name are available.

A rejected create returns `false` and leaves the repository unchanged. Balance changes are deliberately absent from this repository contract; they belong to the financial unit of work alongside immutable history.

## Category repository

`CategoryRepository` loads immutable categories and creates them atomically. Category display-name uniqueness is scoped to category type, while identifiers remain globally unique within the category table.

## Versioned accounts

`VersionedAccount` carries the exact account state observed by an application service and the optimistic version required for a later commit. Versions begin at zero and cannot be negative. An adapter increments the version only as part of a successful financial commit.

## Financial unit of work

`FinancialUnitOfWork` exposes two use-case-shaped operations:

- record one external transaction and its resulting account state;
- record one transfer and both resulting account states.

Each operation returns:

- `COMMITTED` only when every history and balance write is visible together;
- `CONFLICT` for a stale expected account or duplicate history identifier, with no visible write.

Programmer errors such as account effects that do not correspond to the expected accounts are rejected rather than translated into concurrency conflicts. Technical I/O failures will receive an application-level failure translation when the real adapter is implemented.

## Executable contract evidence

The test-only `InMemoryFinancialStore` is a reference adapter, not production persistence. Contract tests verify:

- normalized account-name uniqueness;
- category-name uniqueness within category type;
- initial account version zero;
- atomic external history plus balance update;
- atomic transfer evidence plus both balance updates;
- stale-version rejection without partial history or balance changes.

## SQLite admission boundary

No port imports JDBC or SQLite types. No production in-memory repository has been added. The SQLite adapter, migrations and database files remain blocked by DEP-001 until a corrected stable driver passes the documented dependency-admission review.
