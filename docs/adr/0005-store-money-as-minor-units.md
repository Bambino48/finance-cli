# ADR-0005: Store money as signed 64-bit minor units

- Status: Accepted
- Date: 2026-12-16

## Context

The domain represents money as a canonical `BigDecimal` plus an ISO currency. SQLite has no fixed-precision decimal storage class: values with NUMERIC affinity can become binary floating point. Persistence must preserve exact values for currencies such as XOF with zero fraction digits and EUR with two.

## Decision

Persist monetary values as SQLite `INTEGER` counts of the currency's minor unit. Persist the three-letter currency code and its fraction-digit scale beside each monetary value or through its owning account.

The adapter converts a canonical amount with `amount.movePointRight(fractionDigits).toBigIntegerExact().longValueExact()`. It reconstructs with `BigDecimal.valueOf(minorUnits, fractionDigits)` and then invokes the domain `Money` validation. A stored scale that differs from the runtime ISO metadata is treated as incompatible data and fails closed.

Amounts must fit SQLite's signed 64-bit integer range. Positive transaction and transfer amounts use `1..Long.MAX_VALUE`; account balances use `0..Long.MAX_VALUE`. The adapter reports capacity overflow before executing any SQL write. A resulting balance is checked after loading its current state but before inserting history or updating the account.

## Consequences

- Monetary persistence never uses `REAL`, `double`, implicit rounding or locale-dependent decimal text.
- Equality, ordering and database constraints operate on exact integers.
- XOF values are stored directly because its fraction-digit scale is zero.
- The persistence range is narrower than the domain's arbitrary-precision range and must be exposed as a typed capacity failure.
- Adding values can overflow even when each operand fits; application services must validate the resulting balance before persistence.
- Supporting values beyond signed 64-bit minor units requires a new migration and ADR, not an affinity change in place.

## Implementation evidence

`MinorUnitMoneyCodec` implements this mapping without JDBC or a database dependency. Its tests cover XOF, EUR, USD and KWD, signed `long` boundaries, overflow rejection, stored-scale mismatch, null inputs and 10,000 deterministic exact round trips. Database column typing and `STRICT`-table enforcement remain blocked on the admitted SQLite driver and later integration tests.
