# 0015. A ceiling on entered amounts

Date: 2026-12-05 · Status: Accepted

## Context

`Cents` was bounded only by its 64-bit format, and no rule limited how large a price or payment could be. Derived values grow past what was entered: the yearly equivalent of a daily plan is 365 times its price (BR-4, BR-5), and total paid and the statistics add up every payment (BR-25), a backfill since an old anchor date included (FR-27). Near the 64-bit limit these overflow: Schemathesis found FastAPI's `SUM` failing in SQLite and Spring's yearly equivalent overflowing a `long`, both as 500.

## Decision

- Every amount the API accepts (a subscription's price, a price change, a catalogue plan's price, payment amounts, and amounts in an import file) is at most 100,000,000 cents (1,000,000.00 €), as the contract's `InputCents` (BR-30). Above it is 422 `maximum`.
- Amounts in responses stay `Cents`. With the ceiling, a daily plan backfilled since year 1 adds up to about 3.7 × 10¹⁴ cents, so every derived value and sum fits a 64-bit integer with a wide margin.
- Anchor dates keep no lower bound.

## Alternatives

- **1,000,000,000 cents:** also safe per subscription, but a tenth of the margin for sums across many subscriptions.
- **Reject per write:** keep 64-bit inputs and reject a write whose derived values would overflow. More code in both backends, and sums across subscriptions would still need their own guard.
- **A database `CHECK`:** would need a table rebuild in a new migration; the API is the only writer, so the contract bound is enough.

## Consequences

- No real subscription comes near the ceiling, and no derived value needs overflow handling.
- SRS: BR-30. SDD: API contract. Contract: `InputCents`.
