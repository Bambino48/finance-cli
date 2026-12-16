# ADR-0002: Represent money with BigDecimal and Currency

- Status: Accepted
- Date: 2026-12-16

## Context

FinanceCLI must represent XOF, EUR, USD, GBP and other ISO 4217 currencies exactly. XOF has zero fraction digits, while other currencies commonly use two or three. Binary floating-point arithmetic cannot preserve decimal monetary values reliably.

## Decision

Represent money as an immutable value containing `BigDecimal` and `java.util.Currency`.

- Construct amounts from decimal strings or exact integers only.
- Canonicalize to the currency's default fraction digits with `RoundingMode.UNNECESSARY` at input and persistence boundaries.
- Reject implicit cross-currency arithmetic.
- Require an explicit rounding policy for operations that can create excess scale.
- Permit signed and zero `Money` values for calculations; use cases enforce positive amounts where required.

## Consequences

- `2500 XOF` is valid; `2500.50 XOF` is rejected rather than rounded.
- Equality can use canonical amount and currency without scale ambiguity.
- Callers must consciously choose rounding for ratios, allocations and future exchange operations.
- Non-standard assets or currencies with unavailable fraction metadata require a later explicit policy.
