# 0014. Anchor date and interval change only before a payment is settled

Date: 2026-12-05 · Status: Accepted

## Context

FR-1 lets the user edit a subscription, and the contract's `PATCH` accepted `anchor_date`, `interval_count` and `interval_unit`, but no rule said what happens to payments. Every billing date derives from the anchor and the interval (BR-1), so a change moves the whole schedule. The payment planner would keep expected payments on the old dates, generate every new date since the subscription was added (overdue ones included) next to payments already confirmed on the old dates, and fail when the anchor moved before the first price-history entry.

## Decision

- The anchor date and interval can change only while the subscription has no paid, skipped or failed payment, of any source (BR-29). Otherwise each changed field is 422 `invalid`. Sending the current value is not a change.
- The payment planner removes scheduled payments still `expected` whose due date is no longer a billing date, then generates as usual (BR-6). Since nothing is settled, the result is what a new subscription with that schedule would have.
- The anchor date can't move before the first price-history entry (422 `invalid` on `/anchor_date`), so every billing date has a price in force and history stays append-only.

## Alternatives

- **A new schedule from the edit date** (a `rescheduled_on` column that generation starts from, like `resumed_on`): handles settled history, but needs a migration, a planner input and rules for payments on both schedules, for a rare edit.
- **No schedule edits:** simplest, but contradicts FR-1, and a typo in the anchor date of a new subscription could only be fixed by deleting it.
- **Edit without replanning:** leaves payments that contradict the schedule.

## Consequences

- A typo in a new subscription is fixed in place; a real schedule change after payments were settled means cancelling and adding a new subscription.
- A backfilled subscription is settled from the start, so its schedule is fixed.
- The planner's removal step covers off-schedule payments for every caller, the scheduler included.
- SRS: FR-1, BR-29. SDD: API contract, Scheduler. Contract: `updateSubscription`. Cases: `payment-generation.json`.
