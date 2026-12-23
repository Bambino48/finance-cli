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
Corrections append compensating entries linked to the original.

## Cross-currency transfers

Activity 87 extends the immutable transfer record in migration V006. The operation stores
the source amount, rounded destination amount, positive explicit rate in destination units
per source unit, and explicit rounding mode. Both account updates and the transfer record
commit in the same PostgreSQL transaction. Existing transfers keep their single stored amount,
which continues to apply to both accounts.

For each cross-currency transfer, project four lines. Debit the clearing account in the source
currency and credit the source asset. Debit the destination asset and credit the clearing
account in the destination currency. The clearing accounts are ledger identities keyed by
currency. Reconciliation uses the two asset movements, and reports keep internal transfers
outside external cash flows. Reversals invert the original lines and apply the original
amounts to the assets without recalculating the exchange.

## Exchange-rate history

Migration V007 indexes and projects the exchange evidence stored with posted transfers.
The transfer record remains the source of the quoted rate, rounding mode and financial date.
The history preserves original evidence after compensation and displays the linked reversal
identifier. The projection includes exchange evidence already available on V006 without
backfilling or recalculating the rate.

## Migration and verification

Activity 79 provides a read-only journal projection from both immutable history tables.
The projection reads committed operations in one statement and constructs balanced lines
without a second write or backfill. An opening balance requires independent evidence and is
outside this projection.

Activity 81 records reversals with a unique link to the original operation. Use
`journal reverse --origin EXTERNAL --id <operation-id> --reason "Duplicate expense"`
or use `TRANSFER` for a transfer. Journal lines retain the original financial date, show the
new recording instant in the domain model and expose the original ID in the audit listing.
External spending and cash-flow reports net out the reversed operation in its original period.
The transaction history retains the original event. Use `journal list` to see its counterpart.

A reversal and its balance changes commit together. A second reversal of the same origin is
refused. An account that cannot fund the reversal causes the whole operation to roll back.
To correct an operation, record its reversal and enter the replacement as a separate operation.

Use the legacy source table and row ID as a unique origin for each journal entry so an import
can be retried. Preserve dates, descriptions and identity. A transfer remains one operation
with zero external cash flow. Record independently verified opening balances separately.
Treat unexplained balance differences as reconciliation failures.

Activity 82 compares materialized balances with all asset movements, including reversing
entries. Run `journal reconcile` for all accounts or add `--account Cash` for one account.
The comparison uses one database snapshot. The difference is the stored balance minus the
journal balance. Accounts with no movements start at zero for this calculation. Any unexplained
opening amount therefore appears as a discrepancy. The command returns 1 for discrepancies.

Compare reconstructed asset balances, external cash-flow totals by currency and mapped
history counts before switching reads. Where both representations coexist, write both in the
same database transaction. The characterization tests pin legacy asset effects in XOF and KWD.
Later activities will implement and verify balancing, migration, rollback and corrections.
