# Requirements and test traceability

This matrix distinguishes implemented evidence from work that remains planned.

| Requirement | Primary evidence | Important cases |
|---|---|---|
| FR-ACC-001 | `AccountTest`, `DomainNameTest`, `CreateAccountServiceTest`, `PersistencePortContractTest` | blank/long name, normalized duplicate name, explicit currency, zero opening balance, identifier conflict |
| FR-ACC-002 | Account query service tests | deterministic ordering, no cross-currency total |
| FR-CAT-001 | `CategoryTest`, `DomainNameTest`, `CreateCategoryServiceTest`, `PersistencePortContractTest` | type validation, normalized uniqueness within type, same name across types, identifier conflict |
| FR-TXN-001 | Income service and repository contract tests | positive amount, currency mismatch, exact balance increase |
| FR-TXN-002 | Expense service and repository contract tests | insufficient funds, wrong category type, exact balance decrease |
| FR-TRF-001 | Transfer property, service and integration tests | conservation, same account, currency mismatch, rollback on second write failure |
| FR-TXN-003 | Query service and adapter tests | inclusive ranges, invalid ranges, stable ordering, transfer classification |

## Planned property tests

- Adding then subtracting the same `Money` value in one currency returns the original value.
- Same-currency transfer preserves the sum of source and destination balances.
- Every rejected operation preserves the complete prior state.
- Canonical monetary representation is idempotent.
- Transaction ordering is deterministic for equal dates and timestamps.

## Test data policy

Use small fictional values and generated identifiers. Never import real statements or copy production-like personal descriptions into fixtures.
