# Persistence port contracts

## Purpose

These application-layer ports define the behavior needed by financial use cases without selecting JDBC, SQL or a database driver. They preserve the dependency direction established by ADR-0001 and the atomicity decisions in ADR-0004, ADR-0006 and ADR-0007.

## Account repository

`AccountRepository` supports:

- loading an account together with its non-negative optimistic version;
- atomically creating an account only when both its identifier and normalized name are available.

A create returns `CREATED`, `IDENTIFIER_CONFLICT` or `NAME_CONFLICT`. Every conflict leaves the repository unchanged. Balance changes are deliberately absent from this repository contract; they belong to the financial unit of work alongside immutable history.

## Category repository

`CategoryRepository` loads immutable categories and creates them atomically. Category display-name uniqueness is scoped to category type, while identifiers remain globally unique within the category table.

## Creation application services

`CreateAccountService` and `CreateCategoryService` depend only on these ports and an injected typed identifier generator. They construct valid domain objects, persist them atomically and translate repository outcomes into application-level failures without exposing names or generated identifiers. New accounts always begin with the canonical zero balance for their explicit currency.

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
- precise account identifier and name-conflict outcomes;
- category-name uniqueness within category type;
- precise category identifier and scoped name-conflict outcomes;
- initial account version zero;
- atomic external history plus balance update;
- atomic transfer evidence plus both balance updates;
- stale-version rejection without partial history or balance changes.

Application-service tests additionally verify successful creation, zero opening balances, scoped category uniqueness, typed conflict translation, dependency validation and redacted failure messages.

Financial application services load versioned accounts and immutable categories through the repository ports, derive valid domain effects before persistence, and submit each operation to the financial unit of work exactly once. `RecordExternalTransactionService` coordinates income and expense, while `TransferFundsService` coordinates both transfer sides. Injected clocks and typed identifier generators keep audit evidence deterministic and testable. Missing resources and commit conflicts are translated into redacted application failures; rejected operations leave history and balances unchanged.

## Query ports

`AccountQueryRepository` returns bounded pages ordered by normalized account name and identifier. `TransactionQueryRepository` returns one account's unified history ordered by occurred date descending, recorded timestamp descending and identifier ascending. Queries support inclusive date bounds, category and entry-kind filters, an offset, and a limit between 1 and 200.

The `TransactionView` read model classifies entries as `INCOME`, `EXPENSE`, `TRANSFER_IN` or `TRANSFER_OUT`. External entries require a category, while transfer entries forbid one, preventing internal movements from being reported as external cash flow. Query services return immutable list snapshots and expose no cross-currency aggregate.

## SQLite admission boundary

No port imports JDBC or PostgreSQL types. No production in-memory repository has been added. ADR-0008 removes the SQLite dependency blocker. The PostgreSQL adapter implements account and category creation/loading, atomic external-transaction and transfer commits, deterministic account pages, and filtered unified financial history.
