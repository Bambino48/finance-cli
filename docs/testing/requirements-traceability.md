# Requirements and test traceability

This matrix distinguishes implemented evidence from work that remains planned.

| Requirement | Primary evidence | Important cases |
|---|---|---|
| FR-ACC-001 | `AccountTest`, `DomainNameTest`, `CreateAccountServiceTest`, `PersistencePortContractTest` | blank/long name, normalized duplicate name, explicit currency, zero opening balance, identifier conflict |
| FR-ACC-002 | `QueryServiceTest` | normalized-name and identifier ordering, bounded pages, explicit per-account currencies, no aggregate |
| FR-CAT-001 | `CategoryTest`, `DomainNameTest`, `CreateCategoryServiceTest`, `PersistencePortContractTest` | type validation, normalized uniqueness within type, same name across types, identifier conflict |
| FR-TXN-001 | `RecordExternalTransactionServiceTest`, `TransactionTest`, `AccountTransactionTest`, `PersistencePortContractTest` | positive amount, currency mismatch, income category, exact atomic balance increase, missing resources, commit conflict |
| FR-TXN-002 | `RecordExternalTransactionServiceTest`, `TransactionTest`, `AccountTransactionTest`, `PersistencePortContractTest` | insufficient funds, expense category, exact atomic balance decrease, missing resources, commit conflict |
| FR-TRF-001 | `TransferFundsServiceTest`, `TransferTest`, `TransferPropertiesTest`, `PersistencePortContractTest` | conservation, same account, currency mismatch, insufficient funds, missing accounts, atomic commit conflict |
| FR-TXN-003 | `QueryServiceTest` | inclusive ranges, invalid ranges, category and kind filters, bounded pages, stable ordering, incoming/outgoing transfer classification |

## Planned property tests

- Adding then subtracting the same `Money` value in one currency returns the original value.
- Same-currency transfer preserves the sum of source and destination balances.
- Every rejected operation preserves the complete prior state.
- Canonical monetary representation is idempotent.
- Transaction ordering is deterministic for equal dates and timestamps.

## Test data policy

Use small fictional values and generated identifiers. Never import real statements or copy production-like personal descriptions into fixtures.
