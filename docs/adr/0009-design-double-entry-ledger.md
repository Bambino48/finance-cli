# ADR-0009 — Double-entry ledger design

Status: Proposed for milestone 4

## Model

Today, account balances and immutable transaction or transfer history are written atomically
under [ADR-0006](0006-materialize-balances-and-immutable-history.md).

A journal entry identifies one operation and groups its immutable posting lines. The header
preserves the financial date, recording instant and description. Each line specifies a ledger
account, a debit or credit side, and a positive exact amount in that account's currency.
Existing accounts map to asset accounts. Nominal accounts are keyed by category and currency.

| Operation | Debit | Credit |
| --- | --- | --- |
| Income | Receiving asset | Income category |
| Expense | Expense category | Paying asset |
| Internal transfer | Destination asset | Source asset |
| Verified positive opening balance | Asset | Opening equity for the currency |

Require at least two lines per entry and equal debit and credit totals independently per currency.
An asset balance is debits minus credits. Preserve the overdraft policy for asset movements.
Corrections append compensating entries linked to the original. Cross-currency operations
require a separate design.

## Migration and verification

Activity 79 provides a read-only journal projection from both immutable history tables.
The projection reads committed operations in one statement and constructs balanced lines
without a second write or backfill. An opening balance requires independent evidence and is
outside this projection.

Use the legacy source table and row ID as a unique origin for each journal entry so an import
can be retried. Preserve dates, descriptions and identity. A transfer remains one operation
with zero external cash flow. Record independently verified opening balances separately.
Treat unexplained balance differences as reconciliation failures.

Compare reconstructed asset balances, external cash-flow totals by currency and mapped
history counts before switching reads. Where both representations coexist, write both in the
same database transaction. The characterization tests pin legacy asset effects in XOF and KWD.
Later activities will implement and verify balancing, migration, rollback and corrections.
