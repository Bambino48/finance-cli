# Initial domain model

## Model boundary

The initial model covers the core financial concepts. Version 3 adds budgets, savings goals and recurrence rules. Exchange rates, ledger entries and backup metadata remain deferred.

A `RecurringTransaction` describes income or an expense with a matching category, a positive exact amount, an account, and a first financial date. Weekly, monthly and yearly dates are measured from that first date. A short month clamps its occurrence to the last valid day without moving the anchor for later occurrences.

`PostDueRecurringTransactionsService` accepts a rule, a zero-based resume index, an inclusive cutoff date and a batch size from 1 to 200. It returns the next index and the number of new and previously posted occurrences. Each occurrence has a stable transaction identifier derived from its immutable rule identity and financial date. Use a new identity when replacing a rule. PostgreSQL enforces identifier uniqueness in the same transaction as the balance update.

Posting runs on demand through the application service. Callers supply and retain rules and resume indices. If a batch fails after committing earlier occurrences, replay it from the same index to skip those commits and retry the failed occurrence.

A `SavingsGoal` has a typed `SavingsGoalId`, a trimmed display name of 1 to 100 Unicode code points without control characters, and a strictly positive exact `Money` target. The target defines the goal currency. Diagnostics expose only the identifier.

`SavingsContributions` maintains an immutable history of dated, positive contributions for one goal. It rejects duplicate identifiers, entries for a different goal and currency mismatches. The exact collected amount starts at zero and may exceed the target. Recording a contribution tracks savings without changing account balances.

`SavingsProgress` reports the exact collected and remaining amounts and whether the goal is reached. The remaining amount never goes below zero. The display percentage can exceed 100% and is rounded half up to two decimals. Completion is evaluated independently using exact monetary amounts.

A `Budget` pairs a strongly typed `BudgetId` with an immutable expense category, an exact, strictly positive `Money` spending limit, and a required `BudgetPeriod`. The limit determines the budget currency. Budget diagnostics expose only the budget identifier.

`BudgetPeriod` uses inclusive financial dates. A monthly period spans the first through the last day of a `YearMonth`, including leap days when applicable. Explicit date intervals may span a single day and reject a reversed range.

`TrackBudgetSpendingService` totals posted expenses across accounts for the budget category, period and currency. PostgreSQL sums the exact minor units and returns zero when no expense matches. Other currencies, categories, incomes and transfers do not contribute to the total.

The service evaluates a `BudgetStatus` on demand. The status exposes an overspending alert containing the exact excess in the budget currency only when recorded expenses strictly exceed the limit. Reaching the limit does not trigger an alert.

```mermaid
classDiagram
    class Money {
      +BigDecimal amount
      +Currency currency
      +add(Money) Money
      +subtract(Money) Money
    }
    class Account {
      +AccountId id
      +AccountName name
      +Currency currency
      +Money balance
    }
    class Category {
      +CategoryId id
      +CategoryName name
      +CategoryType type
    }
    class Transaction {
      +TransactionId id
      +AccountId accountId
      +Money amount
      +TransactionKind kind
      +CategoryId categoryId
      +LocalDate occurredOn
      +Instant recordedAt
      +Description description
    }
    class Transfer {
      +TransferId id
      +AccountId sourceAccountId
      +AccountId destinationAccountId
      +Money amount
      +LocalDate occurredOn
      +Instant recordedAt
    }
    Account "1" --> "0..*" Transaction
    Category "1" --> "0..*" Transaction
    Transfer "1" --> "2" Transaction : linked sides
    Transaction --> Money
    Transfer --> Money
```

## Value objects

- `Money`: canonical amount and explicit ISO currency; signed values are allowed for calculations, while commands impose context-specific positivity.
- Identifier types: strongly typed wrappers around UUID values to prevent cross-entity mix-ups.
- `AccountName` and `CategoryName`: normalized for validation and uniqueness while preserving the display value.
- `Description`: optional bounded text with control-character validation.

## Entities

- `Account`: identity, validated display name, currency and non-negative current balance for the initial model. Account closure remains deferred.
- `Category`: identity, display name and immutable income/expense type.
- `Transaction`: one immutable posted external income or expense. Transfer sides remain deferred to the atomic-transfer lot.
- `Transfer`: business operation that computes and returns its source and destination account effects together. It remains distinct from external cash-flow transactions.

Transactions are immutable after posting in the planned persistent model. A later correction policy will use reversal or compensating operations instead of silent mutation.

## Services and ports

- Application services coordinate create-account, create-category, record-income, record-expense, transfer and search use cases.
- Repositories are output ports for accounts, categories and transactions.
- A unit-of-work port owns atomic transfer persistence.
- Clock and identifier generation are injectable boundaries.

The executable output-port semantics are specified in [persistence port contracts](persistence-ports.md). Repository creation methods enforce uniqueness atomically, while balance mutations remain coupled to immutable history through the unit of work.

## Aggregate and consistency choices

An account is the consistency boundary for single-account operations. A transfer spans two accounts and must be coordinated by an application service inside one output-adapter transaction. The domain validates conservation and currency rules before persistence; the adapter guarantees atomic durability.

This avoids a single ever-growing aggregate containing all accounts while still preventing partial transfers.

## Transfer sequence

```mermaid
sequenceDiagram
    actor User
    participant CLI
    participant Service as TransferFundsService
    participant Domain
    participant UoW as FinancialUnitOfWork

    User->>CLI: transfer source, destination, amount
    CLI->>Service: TransferFundsCommand
    Service->>UoW: load both accounts
    UoW-->>Service: source and destination
    Service->>Domain: validate distinct accounts, currency, funds
    Domain-->>Service: transfer effects
    Service->>UoW: persist both effects atomically
    alt persistence succeeds
      UoW-->>Service: commit
      Service-->>CLI: transfer receipt
    else any failure
      UoW-->>Service: rollback
      Service-->>CLI: typed failure
    end
```
