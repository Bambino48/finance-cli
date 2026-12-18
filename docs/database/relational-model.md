# Version 2 relational model

## Scope

This model persists the existing account, category, external transaction and same-currency transfer domain. It deliberately excludes budgets, recurrence, exchange rates, double-entry ledger tables, audit events and backup metadata.

The executable baseline is `V001__initial_financial_schema.sql`. Flyway applies it transactionally and verifies its stored checksum on every startup migration check.

## Entity relationships

```mermaid
erDiagram
    ACCOUNTS ||--o{ EXTERNAL_TRANSACTIONS : records
    CATEGORIES ||--o{ EXTERNAL_TRANSACTIONS : classifies
    ACCOUNTS ||--o{ TRANSFERS : sources
    ACCOUNTS ||--o{ TRANSFERS : receives

    ACCOUNTS {
        uuid id PK
        text display_name
        text normalized_name UK
        text currency_code
        integer currency_fraction_digits
        bigint balance_minor
        bigint version
    }
    CATEGORIES {
        uuid id PK
        text display_name
        text normalized_name
        text category_type
    }
    EXTERNAL_TRANSACTIONS {
        uuid id PK
        uuid account_id FK
        uuid category_id FK
        text transaction_kind
        bigint amount_minor
        text currency_code
        integer currency_fraction_digits
        date occurred_on
        timestamptz recorded_at
        text description
    }
    TRANSFERS {
        uuid id PK
        uuid source_account_id FK
        uuid destination_account_id FK
        bigint amount_minor
        text currency_code
        integer currency_fraction_digits
        date occurred_on
        timestamptz recorded_at
        text description
    }
```

## Storage conventions

- Identifiers use PostgreSQL `UUID`; adapters translate to and from the domain's typed UUID values.
- PostgreSQL native column types and explicit check constraints reject incompatible storage values.
- Amounts and balances are exact signed 64-bit minor units in `BIGINT` as defined by ADR-0005. Floating-point types are forbidden for money.
- Currency codes are uppercase three-letter ISO 4217 codes. The stored fraction digits preserve the interpretation of minor units.
- Financial dates use `DATE`. Audit timestamps use `TIMESTAMPTZ` and are converted to UTC `Instant` values.
- Optional descriptions use `NULL` when absent and never use an empty sentinel.
- Display names retain user spelling; normalized names are the domain's NFKC, `Locale.ROOT` lowercase uniqueness keys.
- JDBC binds every value through prepared statements. SQL never interpolates user input.

## Tables and constraints

### `accounts`

| Column | Null | Rule |
|---|---:|---|
| `id` | no | Primary key; canonical UUID text |
| `display_name` | no | 1–100 Unicode code points; validated by the domain |
| `normalized_name` | no | Unique across accounts |
| `currency_code` | no | Three uppercase ASCII letters |
| `currency_fraction_digits` | no | Integer in the supported range `0..9` |
| `balance_minor` | no | Integer greater than or equal to zero |
| `version` | no | Integer greater than or equal to zero; incremented on every balance change |

The tuple `(id, currency_code, currency_fraction_digits)` is additionally unique so child rows can use a composite foreign key that prevents cross-currency history.

### `categories`

| Column | Null | Rule |
|---|---:|---|
| `id` | no | Primary key; canonical UUID text |
| `display_name` | no | 1–80 Unicode code points; validated by the domain |
| `normalized_name` | no | Domain-normalized uniqueness key |
| `category_type` | no | `INCOME` or `EXPENSE` |

`(category_type, normalized_name)` is unique. `(id, category_type)` is also unique to support the transaction kind foreign key.

### `external_transactions`

| Column | Null | Rule |
|---|---:|---|
| `id` | no | Primary key; canonical UUID text |
| `account_id` | no | References an account with matching currency and scale; delete restricted |
| `category_id` | no | References a category with matching transaction kind; delete restricted |
| `transaction_kind` | no | `INCOME` or `EXPENSE` |
| `amount_minor` | no | Integer strictly greater than zero |
| `currency_code` | no | Must match the referenced account |
| `currency_fraction_digits` | no | Must match the referenced account |
| `occurred_on` | no | ISO financial date |
| `recorded_at` | no | UTC audit instant |
| `description` | yes | At most 500 Unicode code points; validated by the domain |

Composite foreign keys `(account_id, currency_code, currency_fraction_digits)` and `(category_id, transaction_kind)` enforce the two cross-entity invariants without triggers.

### `transfers`

| Column | Null | Rule |
|---|---:|---|
| `id` | no | Primary key; canonical UUID text |
| `source_account_id` | no | References an account with matching currency and scale; delete restricted |
| `destination_account_id` | no | References an account with matching currency and scale; delete restricted |
| `amount_minor` | no | Integer strictly greater than zero |
| `currency_code` | no | Must match both referenced accounts |
| `currency_fraction_digits` | no | Must match both referenced accounts |
| `occurred_on` | no | ISO financial date |
| `recorded_at` | no | UTC audit instant |
| `description` | yes | At most 500 Unicode code points; validated by the domain |

A check constraint requires distinct source and destination identifiers. Two composite foreign keys guarantee that both accounts have the transfer currency and scale.

## Index plan

Primary and unique constraints create their required indexes. Add only query-driven secondary indexes:

- `external_transactions(account_id, occurred_on DESC, recorded_at DESC, id)` for account history.
- `external_transactions(category_id, occurred_on DESC, recorded_at DESC, id)` for category filtering.
- `transfers(source_account_id, occurred_on DESC, recorded_at DESC, id)` for outgoing history.
- `transfers(destination_account_id, occurred_on DESC, recorded_at DESC, id)` for incoming history.

Date-only searches can initially use the account/category prefixes. PostgreSQL 17.11 integration tests verify the exact definitions of all four history indexes and confirm with `EXPLAIN` that each index is eligible for its ordered lookup. New indexes still require measured query evidence.

## Atomic write sets

| Use case | Rows written in one unit of work |
|---|---|
| Create account | one `accounts` row |
| Create category | one `categories` row |
| Record income or expense | one `external_transactions` row and one versioned `accounts` update |
| Transfer | one `transfers` row and two versioned `accounts` updates |

No repository method commits one row independently. Any constraint, capacity, concurrency or I/O failure rolls back the entire write set.

## Read model and deterministic ordering

External transactions and transfers remain separate persisted concepts. Transaction history is an application-level union that projects each transfer as an incoming or outgoing item without classifying it as external cash flow. The stable order is `occurred_on DESC`, `recorded_at DESC`, then identifier.

## Integrity and evolution

- Foreign keys and explicit check constraints provide defense in depth; domain validation remains authoritative for Unicode code-point and ISO-currency rules.
- Posted history has no update or delete operation in Version 2; corrections remain deferred until a compensating-entry policy exists.
- Startup verifies the migration history before opening normal commands.
- Reconciliation integration tests rebuild zero-opening account balances from complete income, expense, outgoing-transfer and incoming-transfer history, then compare them with the materialized balances.
- A future double-entry model must migrate every source row losslessly, compare reconstructed balances, and retain a reversible backup before destructive schema changes.
- PostgreSQL storage, dumps and replicas contain confidential financial data. Server access, transport security and encryption-at-rest policy remain operational responsibilities.

## Decisions deferred to later activities

- Exact connection-pool, timeout and TLS settings outside the local loopback profile.
- Repository interfaces and SQL statement layout.
- Database provisioning, least-privilege role, backup and restore workflow.
