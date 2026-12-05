# 0016. A ten-year backfill window

Date: 2026-12-05 · Status: Accepted

## Context

A backfill records every billing date from the anchor date up to the day the subscription is added (FR-27), and dates reach back to year 1. Schemathesis sent a daily plan anchored in 476: about 568,000 payments in one request. FastAPI answered 504 after nginx's 60 seconds and blocked other requests meanwhile; Spring took 17 seconds. From 1970 the same request takes 2.6 and 1.2 seconds.

## Decision

- `backfill: true` is allowed only when the anchor date is on or after the creation day minus 10 years (BR-31), with the 29th of February clamped to the 28th as both date libraries do. Otherwise it is 422 `invalid` on `/backfill`.
- Anchor dates themselves stay unbounded: an old yearly plan keeps its real anchor and is simply added without a backfill.
- The limit lives in the billing core next to the planner (`can_backfill`, `PaymentPlanner.canBackfill`).

## Alternatives

- **Anchor dates from 1970:** bounds the work too, but rejects a real old anchor for every subscription, backfill or not.
- **No bound with bulk inserts:** faster, but a daily plan since year 1 is about 740,000 rows and could still outlast the proxy timeout.

## Consequences

- A daily plan backfills at most about 3,650 payments, in well under a second.
- History older than 10 years can't be backfilled; it can still be recorded as manual payments.
- SRS: FR-27, BR-31. SDD: API contract. Contract: `createSubscription`, `SubscriptionCreate.backfill`.
