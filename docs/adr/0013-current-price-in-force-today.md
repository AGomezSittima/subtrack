# 0013. The current price is the one in force today, computed on read

Date: 2026-12-05 · Status: Accepted

## Context

A price change can take effect in the future (FR-6, FR-7). The contract described a subscription's `price_cents` as "the latest price-history entry" and the SDD as a column that "mirrors the latest price\_history row". With a change dated next month, the subscription would then show, and count in its monthly equivalent (FR-4), a price that isn't charged yet. A subscription whose anchor date is still ahead has no entry in force at all, because its first entry starts at the anchor.

## Decision

- The current price is the price-history entry in force today (the latest `effective_from` on or before today), or the earliest entry while none is in force yet.
- Responses compute it on every read with the billing core (`current_price` / `Renewals.currentPrice`), together with the monthly and yearly equivalents and the next renewal date. Today is the home time zone's date, as everywhere ([0008](0008-configurable-time-zones.md)).
- `subscription.price_cents` stays in the schema and is rewritten with the current price on every write to the subscription, so the database reads sensibly. No response or rule reads it.
- A price change can't take effect before the anchor date, since no billing date could ever use it.

## Alternatives

- **Latest entry, as written before:** a stored mirror that never goes stale, but it shows tomorrow's price today.
- **Price in force today, stored and refreshed by the scheduler:** responses would be wrong between the change date and the next run, and the column would be a second source of truth with its own refresh step.
- **Drop the column:** a table rebuild for no behavioral gain, and the database would lose a readable price.

## Consequences

- A future price change shows from its effective date without any write or job.
- Every read of a subscription loads its price history; lists load all histories in one query.
- The stored `price_cents` can lag behind for a subscription that isn't written after a change takes effect. Nothing depends on it, and the scheduler's runs (which write payments) refresh it.
- SRS: FR-4, FR-6. SDD: Database schema (`subscription.price_cents`), API contract, Backend design. Contract: `Subscription.price_cents`, `createPriceChange`.
