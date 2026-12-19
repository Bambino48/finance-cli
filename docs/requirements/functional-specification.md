# Functional specification

## Purpose

This specification defines the first usable product slice without committing to a CLI syntax or database schema prematurely. Requirement identifiers remain stable and will be referenced by tests and release evidence.

## Terms

- **Account:** a local representation of one financial balance in exactly one currency.
- **External transaction:** income received from, or expense paid to, something outside the user's accounts.
- **Transfer:** one atomic movement between two user accounts; it is not external income or expense.
- **Available balance:** the current account balance under the initial no-overdraft policy.
- **Occurred date:** the user-provided financial date, independent from the UTC audit timestamp.

## Version 1 use cases

### FR-ACC-001 — Create an account

The user can create an account with a unique identifier, a non-blank display name and an ISO 4217 currency.

Acceptance criteria:

- A name is trimmed and contains between 1 and 100 Unicode characters.
- Currency is explicit; the configured default is used only when the caller omits it.
- The initial balance is zero in the account currency.
- Duplicate names are rejected case-insensitively among active accounts.
- Invalid input creates no account.

### FR-ACC-002 — List account balances

The user can list active accounts and their balances without combining different currencies into one total.

Acceptance criteria:

- Every balance displays an explicit currency.
- Results are ordered deterministically by normalized account name, then identifier.
- A cross-currency grand total is not produced without an explicit conversion policy.

### FR-CAT-001 — Create a category

The user can create an income or expense category with a unique name within its type.

Acceptance criteria:

- A category name is trimmed and contains between 1 and 80 Unicode characters.
- Category type is either `INCOME` or `EXPENSE`.
- Duplicate names within the same type are rejected case-insensitively.
- A category cannot silently change type after use.

### FR-TXN-001 — Record income

The user can record a positive external income against one account and one income category.

Acceptance criteria:

- Amount currency equals account currency.
- Amount is strictly positive and valid for the currency's fraction digits.
- Occurred date, description and category are validated.
- Account balance increases by exactly the amount.
- Rejection leaves the account and transaction history unchanged.

### FR-TXN-002 — Record an expense

The user can record a positive external expense against one account and one expense category.

Acceptance criteria:

- Amount currency equals account currency.
- Amount is strictly positive and valid for the currency's fraction digits.
- Expense category type is `EXPENSE`.
- The resulting balance cannot be negative under the initial policy.
- Account balance decreases by exactly the amount.
- Rejection leaves the account and transaction history unchanged.

### FR-TRF-001 — Transfer funds

The user can transfer a positive amount atomically between two distinct accounts using the same currency.

Acceptance criteria:

- Source and destination accounts are distinct and active.
- Both accounts and the amount use the same currency.
- Source balance is sufficient.
- Debit and credit either both succeed or neither is visible.
- The sum of both account balances is unchanged.
- The transfer is excluded from external income and expense totals.
- One transfer identifier links both sides.

### FR-TXN-003 — List and search transactions

The user can list transactions by account and filter by inclusive date range, category and transaction kind.

Acceptance criteria:

- Results use a deterministic order: occurred date descending, audit timestamp descending, identifier.
- An invalid range in which `from` is after `to` is rejected.
- Transfer sides are identifiable and cannot be misreported as external cash flow.

## Input constraints

- Descriptions are optional, trimmed and limited to 500 Unicode characters.
- Control characters other than normalized line-free text are rejected from names and descriptions.
- User-entered amounts are parsed from decimal strings, never binary floating-point values.
- Scientific notation is rejected at the CLI boundary for predictable financial input.
- Dates use ISO 8601 `yyyy-MM-dd` at external boundaries.

## Error behavior

- Validation errors identify the field and violated rule without exposing stack traces.
- Domain conflicts and missing resources are distinguishable from invalid syntax.
- Rejected commands never partially update balances or history.
- Stable CLI exit codes are `0` for success, `1` for rejected operations, `2` for invalid input, and `3` for technical failures.

## Deferred behavior

Account closure, transaction correction, deletion, recurring transactions, budgets, savings, multi-currency transfers and exchange rates require separate specifications. Posted financial history will not be destructively edited once persistence and accounting rules are introduced.
