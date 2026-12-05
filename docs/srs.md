# Subtrack — Software Requirements Specification (SRS)

Nov 10, 2026 · @Alvaro

## Introduction

This SRS specifies **what** Subtrack does. **How** it is built (stack, schema, API, deployment) is in the SDD: Subtrack — Software Design Description (SDD).

Subtrack is a local, single-user app to track subscriptions, record their payments, get reminded before renewals and see cost statistics. It is also a learning project: the same requirements are implemented by two interchangeable backends.

### Definitions

| Term | Meaning |
| --- | --- |
| Subscription | A recurring charge for a service, e.g. Spotify Premium |
| Billing interval | A count and a unit (day, week, month, year): "every 3 months" |
| Anchor date | The first billing date; all later billing dates derive from it |
| Expected payment | A billing date generated from the schedule, not yet confirmed |
| Monthly equivalent | The cost of a subscription spread over one month, whatever its interval |
| Backfill | Recording past billing dates as already paid when adding an existing subscription |
| Ends on | The last day of access of a cancelled subscription; no payments on or after it |
| Archive | Hide a subscription from lists, totals and reminders while keeping its payment history |
| Passcode | Optional secret that locks the app; it protects against someone using an open computer, not against reading the data file |
| Catalogue service | A known service with its typical plans, used to prefill new subscriptions |
| Built-in service | A catalogue service shipped with the app, identified by a stable key; it can be edited and hidden, never deleted |
| User service | A catalogue service the user added; it can be edited and deleted |

## Overall description

**User.** One person, on their own computer. There are no accounts and no sharing.

**Constraints**

- Single user, no accounts. An optional passcode can lock the app (FR-40 to FR-45).
- One currency: euros.
- Runs locally as a container stack the user starts and stops at will.
- Two backend implementations must behave identically (NFR-6).

**Assumptions.** The computer is often off or the app stopped; nothing may be lost while it is down (BR-19). The host disk is encrypted (e.g. FileVault, BitLocker, LUKS); the app does not encrypt its own data.

**Goals**

1. Know at any time what you pay per month and per year, and what is due next.
2. Keep an accurate record of what was actually paid, including price changes.
3. Compare two backend stacks on identical requirements and identical tests.

## Functional requirements

IDs (FR-x) are meant to be referenced from tests and commits in both backends.

### Subscriptions

- **FR-1** Create, edit and delete a subscription: name, category, plan name, price, billing interval (count + unit: day, week, month, year), anchor date, optional trial end date, payment method label, website, cancel URL, notes. The anchor date and billing interval can be changed only while the subscription has no paid, skipped or failed payment (BR-29).
- **FR-2** Pick the service from the catalogue to prefill name, category, website, logo and plan (name, interval, and price when the plan has one); free text is always allowed. The catalogue is only a template for new subscriptions: changing it never changes existing ones.
- **FR-3** Change status: trial, active, paused, cancelled. Cancelling records the cancellation date and an access end date (ends on), which can be a year or more later (e.g. a yearly Proton plan cancelled early); the subscription shows "Ends on \<date>" until then. Paused subscriptions generate no payments or renewal reminders while paused. A pause or cancellation date can't be after today, and ends on can't be before the cancellation date.
- **FR-4** Show the next renewal date and the monthly-equivalent cost for each subscription. The current price is the one in force today, or the first price while the anchor date is still ahead. The next renewal date is the first billing date on or after today; a paused or archived subscription has none, and a cancelled one has one only before its ends on.
- **FR-5** List subscriptions with filter (status, category) and sort (next renewal, cost, name).
- **FR-27** When a new subscription's anchor date is in the past, the user can choose to backfill: every past billing date is recorded as paid at the price in force, so history and statistics start complete. A backfill reaches back at most 10 years (BR-31).
- **FR-28** Archive a subscription: it disappears from lists, totals and reminders, but its payments stay in spending history. Archiving also stops payment generation and auto-confirm and removes its future expected payments; unarchiving generates payments again from that day on (BR-27). Archived subscriptions can be listed and restored.
- **FR-29** Deleting a subscription first shows a warning with how many payments and how much past spend will disappear from history, and offers to archive instead.
- **FR-46** When the payment method label or the notes look like sensitive data (a full card number or an IBAN), the form shows a warning recommending a short label such as "Visa ··4417". The warning does not block saving.

### Catalogue

- **FR-47** Add your own catalogue services: name, optional website domain, category and plans.
- **FR-48** Edit any catalogue service, built-in ones included: name, domain, category and plans.
- **FR-49** Hide a built-in service and show it again. Hidden services are not offered when picking a service, but can still be listed.
- **FR-50** Delete your own catalogue services; subscriptions created from them stay, unlinked. Built-in services can't be deleted, only hidden.
- **FR-51** Any catalogue plan can have an optional price, entered by the user, that prefills new subscriptions. Built-in services ship without prices.
- **FR-52** App updates only add built-in services that aren't installed yet. They never change, show again or remove a service, so nothing the user edited or hid is overwritten.

### Price history

- **FR-6** Changing the price asks for an effective date and stores a price-history entry instead of overwriting. The effective date can't be before the anchor date.
- **FR-7** Expected payments due on or after the effective date use the new price.

### Payments

- **FR-8** The app generates expected payments from each active subscription's schedule, up to a configurable horizon (default 60 days ahead).
- **FR-9** Confirm an expected payment as paid, with an optional different amount and paid date; mark it skipped or failed; add a note.
- **FR-10** When a confirmed amount differs from the current price, offer to record a price change.
- **FR-11** Optional per-subscription auto-confirm: expected payments become paid on their due date.
- **FR-12** Record a one-off manual payment not generated by the schedule.
- **FR-13** Payment list per subscription and globally, filterable by status and date range.

### Reminders and notifications

- **FR-14** A global default reminder (N days before each renewal, default 3).
- **FR-15** Per-subscription reminders: a different lead time (0 to 365 days), or renewal reminders turned off. Turning them off keeps the chosen lead time for when they are turned back on.
- **FR-16** Built-in events: trial ending (default 3 days before), yearly renewal (default 14 days before), payment still expected after its due date (overdue), cancelled subscription about to end (default 7 days before, and on the end date).
- **FR-17** Notifications appear in an in-app list with an unread badge; mark one or all as read; open the related subscription or payment. Each notification has a severity (info, warning, critical) shown by color and icon.
- **FR-18** Notifications exist only inside the app. There is no email, push or phone channel, by decision.
- **FR-30** When the app is opened and the catch-up has run, a "While you were away" summary lists every new notification, grouped as ending soon, overdue and renewing soon. It stays until the user dismisses it.
- **FR-31** Ending-soon and overdue items stay pinned at the top of the dashboard until resolved (payment confirmed, skipped or failed; subscription ended or reactivated).

### Statistics

- **FR-19** Totals: monthly-equivalent and yearly-equivalent cost of subscriptions that will be charged again; archived subscriptions never count.
- **FR-20** Breakdown by category and by payment method.
- **FR-21** Upcoming payments in the next 7 and 30 days, with total.
- **FR-22** Spend over time by month: actual (paid) for the past, projected (expected) for the coming months.
- **FR-23** Planned vs actual per month, and count of skipped/failed payments.
- **FR-24** Yearly vs monthly comparison when a subscription's catalogue entry has a monthly and a yearly plan with the same plan name, both with a price (FR-51).

### Data

- **FR-25** Export all data as JSON and CSV; import from the same JSON format.
- **FR-26** One settings page groups every setting: appearance, language and region, reminders, payments, logos, privacy lock, and data (export/import).

### Localization

- **FR-32** The UI is available in English and Spanish, switchable in settings; the default follows the browser language.
- **FR-33** Dates, numbers and amounts are formatted for the selected language (11,99 € in Spanish, €11.99 in English). The currency is always EUR.
- **FR-34** All user-facing text is translated, including notifications and error messages.

### Appearance and region

- **FR-35** Theme: light, dark, or follow the system (default).
- **FR-36** Font size: small, default or large. The whole interface scales with it, not only text.
- **FR-37** Reduced motion: follow the system (default), or always reduce.
- **FR-38** First day of the week, used by date pickers and calendar views (default Monday).
- **FR-39** Appearance settings apply immediately and are the same in any browser.
- **FR-53** Home time zone, an IANA name such as Europe/Madrid. It decides which date is today for every business rule (BR-3). On first use it is set to the browser's time zone, and the app shows a notice saying so and pointing to settings. It can be changed at any time; changing it never changes stored dates.
- **FR-54** Display time zone, used to show times of day (for example when a notification fired or the scheduler last ran). It follows the device while unset (the default) or is pinned to an IANA name. Calendar dates such as due dates look the same in every zone.

### Privacy lock

The privacy lock stops casual use of the app by someone at a computer that is already logged in. It does not protect the data file itself: that relies on the operating system's screen lock and disk encryption (see Assumptions). The UI calls it a privacy lock and does not describe it as encryption or data protection.

- **FR-40** Optional alphanumeric passcode of at least 6 characters, off by default.
- **FR-41** Lock policy, when a passcode is set: on every open of the app, after 5, 15, 30 or 60 minutes without user activity, or manual only. Default: after 15 minutes. Background activity (such as checking for new notifications) does not count as user activity.
- **FR-42** A "Lock now" button is always available while a passcode is set.
- **FR-43** While locked, the app shows only a full lock screen: no subscription data, totals, names, notifications or counts. Data is also unreachable through the API.
- **FR-44** After 5 wrong attempts, each further attempt is delayed, doubling up to 15 minutes. A correct passcode resets the counter.
- **FR-45** Changing or removing the passcode requires the current one. A forgotten passcode can be removed only with a command run on the machine hosting the app.

## Domain concepts

The information the system keeps, independent of how it is stored (the schema is in the SDD).

| Concept | Information |
| --- | --- |
| Catalogue service | Name, website domain (optional), category, typical plans with interval and optional price, built-in or user-created, hidden (built-ins only) |
| Subscription | Service, category, plan, current price, billing interval, anchor date, status, trial end, cancellation date, ends on, pause date, resume date, archived, unarchive date, payment method label, auto-confirm, reminder override, website, cancel link, notes |
| Price change | New price and the date it takes effect |
| Payment | Due date, expected amount, paid amount and date, status (expected, paid, skipped, failed), origin (scheduled, backfill, manual), note |
| Notification | Type, severity, related subscription or payment, message parameters (the text is rendered in the user's language), date it fired, read or unread |
| Settings | Reminder defaults, payment horizon, logo service key, language, theme, font size, reduced motion, first day of week, home time zone, display time zone, passcode (stored only in a form that cannot be reversed), lock policy |

**Categories:** music, video, vpn, cloud, ai, software, domains, gaming, news, education, other.

### Initial catalogue

The app ships with 54 built-in services across the categories (music, video, VPN, cloud storage, AI, software, domain registrars, gaming and education), with their plan names and billing intervals but no prices: prices differ by country and change often, so the user enters them (FR-51). The list lives in the repository and only grows; a later version can add services but never changes the ones already shipped (FR-52).

Domain names have no special model: each domain is its own subscription, picked from its registrar's catalogue entry (for example Cloudflare Registrar, yearly).

## Business rules

These rules are the shared core of both backends. Each one becomes a test case that both must pass with identical results.

### Renewal dates

- **BR-1** The n-th billing date is always computed from the anchor date: `anchor + n × interval`, never from the previous billing date. This avoids drift (31st → 28th → 28th forever).
- **BR-2** If the target month is shorter than the anchor day, clamp to the last day of that month.
- **BR-3** Billing dates (anchors, due dates, trial end, ends on, pause and resume dates) are plain calendar dates with no time of day or time zone, and are never converted. "Today" is the current date in the home time zone (FR-53). Every rule that compares with today uses it, as does the date a subscription was added: due, overdue, reminders, the payment horizon and catch-up. Until a home time zone is set, today is the date in UTC. Changing the home time zone recalculates nothing: stored dates stay as they are, and the new zone applies from the next request and scheduler run.

| Anchor | Interval | Next dates | Rule |
| --- | --- | --- | --- |
| 2026-01-31 | 1 month | 2026-02-28, 2026-03-31, 2026-04-30 | BR-1, BR-2 |
| 2026-01-31 | 3 months | 2026-04-30, 2026-07-31, 2026-10-31 | BR-1, BR-2 |
| 2024-02-29 | 1 year | 2025-02-28, 2026-02-28, 2028-02-29 | BR-1, BR-2 |
| 2026-11-10 | 1 week | 2026-11-17, 2026-11-24 | BR-1 |
| 2026-11-10 | 14 days | 2026-11-24, 2026-12-08 | BR-1 |

### Cost normalization

- **BR-4** Monthly equivalent = price ÷ interval in months, where 1 year = 12 months; weekly plans charge 52/12 times a month and daily plans 365/12 times. Compute exactly, round half-up to cents only for display and totals.
- **BR-5** Yearly equivalent = monthly equivalent × 12.
- **BR-22** Derived values (monthly and yearly equivalents, and their totals) are computed exactly and rounded once, half-up to the cent, only at the end. A derived value is never computed from another rounded value: the yearly equivalent is the exact monthly × 12, rounded once.
- **BR-25** Sums of prices and recorded payments (spend per month, total paid) are whole cents and are never rounded.
- **BR-30** An amount the user enters or imports (a price, a price change, a payment amount) is at most 1,000,000.00 €, so every derived value and sum stays exact.
- **BR-26** When parts must add up to a shown total (category breakdown, charts), parts are allocated by largest remainder: round every part down, then give the leftover cents one by one to the parts with the largest remainders. Example: three weekly plans at 2.99 € are 12.9567 € each; the total is 38.87 € and the parts show 12.96 €, 12.96 € and 12.95 €. Before allocating, parts are always put in a fixed order: categories by key, subscriptions by id. When two remainders are equal, the earlier part gets its cent first.

| Price | Interval | Monthly equivalent |
| --- | --- | --- |
| 11.99 € | 1 month | 11.99 € |
| 49.99 € | 1 year | 4.17 € |
| 14.99 € | 3 months | 5.00 € |
| 2.99 € | 1 week | 12.96 € |

### Payment generation

- **BR-6** For each active or trial subscription, create `expected` payments for every billing date on or after the day the subscription was added to the app (the date of its creation in the home time zone, BR-3), up to and including today + horizon. Earlier billing dates are generated only by a backfill (FR-27). Pausing, resuming and archiving narrow this further (BR-10, BR-27).
- **BR-7** Generation is idempotent: the unique key (subscription\_id, due\_date) means re-running it never duplicates.
- **BR-8** `expected_cents` = the price-history entry in force on the due date.
- **BR-9** A price change updates `expected_cents` on payments still `expected` with due\_date ≥ effective\_from. Paid, skipped and failed payments never change.
- **BR-10** Pausing or cancelling deletes scheduled payments still `expected` with due\_date after the pause date, or on or after ends\_on when cancelling. ends\_on defaults to the next billing date after cancellation and can be edited. While paused, no payments are generated. Resuming generates only billing dates on or after the resume date, so no payments are created for the paused period. Reactivating a cancelled subscription works the same way, from the reactivation date. Dates are still calculated from the anchor (BR-1), so the day of the month never changes.
- **BR-11** With auto\_confirm on, an `expected` payment becomes `paid` on its due date with paid\_cents = expected\_cents.
- **BR-12** A trial subscription becomes active on the run after trial\_end\_date, unless cancelled first.
- **BR-27** Archiving stops payment generation, reminders and auto-confirm for the subscription, and deletes its scheduled payments still `expected` with due\_date after the archive date. Past payments are kept. Unarchiving generates only billing dates on or after the unarchive date, like resuming (BR-10).
- **BR-28** A subscription with status trial must have a trial end date. It is required when a trial is created and can't be cleared while the subscription is a trial.
- **BR-29** The anchor date and billing interval can change only while the subscription has no paid, skipped or failed payment. A change replaces its scheduled payments still `expected`: those whose due date is no longer a billing date are deleted, and the new billing dates are generated as for a new subscription (BR-6). The anchor date can't move before the first price-history entry.
- **BR-31** A backfill is allowed only when the anchor date is at most 10 years before the day the subscription is added (the same day 10 years earlier, or the 28th of February for the 29th). An older anchor date is still valid without a backfill.

### Reminders

- **BR-13** For each upcoming `expected` payment of a subscription with reminders on, a renewal notification fires on due\_date − lead time: the subscription's `reminder_days` when set, else the global default. The global lead times are always 0 to 365 days and can't be turned off.
- **BR-14** Yearly-or-longer intervals use `yearly_reminder_days` instead of the normal lead time and fire a yearly renewal notification. Yearly or longer means unit year (any count) or unit month with a count of 12 or more; intervals in days or weeks never count, however long. A per-subscription lead time (FR-15) replaces it for yearly plans too. Turning a subscription's reminders off stops its renewal and yearly renewal notifications, but not trial ending, ending or overdue ones.
- **BR-15** Trial ending fires on trial\_end\_date − `trial_reminder_days`.
- **BR-16** Overdue fires once, the day after due\_date, for a payment still `expected`.
- **BR-17** Every notification has a dedupe key `type:subscription_id:trigger_date`. It uses the trigger date (the day the notification is due to fire), not the event date, so both ending notifications for the same ends\_on are kept (BR-23). Creating a notification whose key already exists is a no-op.
- **BR-21** An overdue payment stays `expected` until the user confirms, skips or fails it. The app never changes its status on its own.
- **BR-23** An ending notification fires on ends\_on − `ending_reminder_days` (default 7) and again on ends\_on, for cancelled subscriptions only.
- **BR-24** Severity: overdue is critical; ending and trial ending are warning; renewal and yearly renewal are info.

### Scheduler and catch-up

- **BR-18** One job, run on backend startup and then every hour. Steps in order: activate ended trials, generate payments, auto-confirm, create notifications, store `last_scheduler_run`.
- **BR-19** Catch-up: notifications are created for every trigger date from the date of `last_scheduler_run` in the home time zone to today, both inclusive, so reminders that fell while the containers were stopped still appear on the next start. On the first run, only today's triggers are created. A renewal, yearly renewal, trial-ending or ending trigger is skipped when its event date (due date, trial end date, ends\_on) is before today, or when its payment is no longer `expected`. An event today still fires. Overdue fires once, while the payment is still `expected`.
- **BR-20** The job is safe to run any number of times (BR-7, BR-17), so a restart mid-run is harmless.

## Non-functional requirements

| ID | Requirement |
| --- | --- |
| NFR-1 | Runs locally as a container stack; starting and stopping each take one command. |
| NFR-2 | Data persists across stops, restarts and rebuilds until the user deletes it. |
| NFR-3 | The app is not reachable from other machines, and the data store is not reachable from outside the stack. |
| NFR-4 | After start, the app is usable within 30 seconds on a typical laptop. |
| NFR-5 | Works in current desktop browsers and stays usable at phone width. |
| NFR-6 | Two backend implementations expose the same API, pass the same business-rule tests, and share data, so switching needs no migration. |
| NFR-7 | Amounts are exact to the cent; totals never drift from rounding. |
| NFR-8 | The server side makes no outbound network calls; only logos are loaded from the internet, by the browser. |
| NFR-9 | Stored dates and timestamps use one canonical ISO text format, whichever backend wrote them; data written by one backend reads identically in the other. |
| NFR-10 | Uses the latest stable versions of languages, frameworks and tools that are compatible with each other. |
| NFR-11 | The passcode is never stored, logged or returned in readable form. The lock is enforced by the server, not only hidden in the UI. |

## Out of scope and open questions

**Out of scope for v1:** user accounts and multiple users, encryption of the stored data, currencies other than EUR, email or push notifications, bank or card imports, receipt-email parsing, shared subscriptions split between people, budgets and spending limits. Services' own APIs are not used: none expose billing data to third parties.

**Decided**

| Date | Question | Decision |
| --- | --- | --- |
| 2026-11-10 | Backfill past payments | Yes, optional per new subscription (FR-27) |
| 2026-11-10 | Overdue payments | Stay expected until the user acts (BR-21) |
| 2026-11-10 | Initial catalogue | Mainstream services, starting with the list under Initial catalogue |
| 2026-11-10 | Frontend and logo provider | Design decisions, recorded in Subtrack — Software Design Description (SDD) |
| 2026-11-10 | Cancelled but still active | Ends on date (FR-3, BR-10, BR-23) |
| 2026-11-10 | Deleting a subscription | Warn and offer archive (FR-28, FR-29) |
| 2026-11-10 | Rounding of totals | Round once at the end (BR-22) |
| 2026-11-10 | Notification channels | In-app only, made prominent (FR-17, FR-30, FR-31) |
| 2026-11-10 | UI language | English and Spanish (FR-32 to FR-34) |
| 2026-11-10 | Settings page | Appearance, region and privacy lock added (FR-26, FR-35 to FR-45) |
| 2026-11-21 | Payment horizon and creation day | Both inclusive: from the day the subscription was added up to today + horizon (BR-6) |
| 2026-11-21 | Billing dates during a pause | Not generated; resuming or reactivating generates from that day, keeping the anchor's day (BR-10) |
| 2026-11-21 | Yearly reminders | Unit year, or 12 or more months; the override and -1 apply to them too (BR-14) |
| 2026-11-21 | Notification dedupe key | Built from the trigger date (BR-17) |
| 2026-11-21 | Catch-up of past events | Skipped when the event is before today or the payment is no longer expected; overdue fires once (BR-19) |
| 2026-11-21 | Allocation ties | Earlier part first, parts in a fixed key or id order (BR-26) |
| 2026-11-21 | Archived subscriptions | No generation, reminders or auto-confirm; future expected payments removed (FR-28, BR-27) |
| 2026-11-21 | Trial end date | Required while in trial (BR-28) |
| 2026-11-23 | Catalogue content and updates | 54 built-in services without prices, editable and hideable by the user; updates only add new services (FR-2, FR-47 to FR-52) |
| 2026-11-23 | Time zones | "Today" from the backend in a home time zone; timestamps shown in a display time zone; no recalculation (BR-3, FR-53, FR-54) |
| 2026-11-23 | Domain names | One subscription per domain, from the registrar's catalogue entry |
| 2026-11-23 | Following the device; empty text | An unset display time zone follows the device; an empty or blank optional text field is stored as no value (FR-1, FR-54) |
| 2026-11-23 | Turning reminders off | A per-subscription on/off switch, separate from the lead time, replaces the -1 value; the global lead times can't be turned off (FR-15, BR-13, BR-14) |
| 2026-11-23 | Spaces around text | Text is never empty and never starts or ends with a space, tab or line break; the app trims what is typed, and values sent otherwise are rejected, never changed (FR-1, FR-26, FR-47, FR-48) |
| 2026-12-05 | Current price | The price in force today, so a future price change shows from its date (FR-4, FR-6) |
| 2026-12-05 | Changing anchor date or interval | Only before any payment is settled; the expected payments follow the new schedule (FR-1, BR-29) |
| 2026-12-05 | Pause and cancellation dates | Not after today; ends on not before the cancellation date (FR-3) |
| 2026-12-05 | Largest amount | 1,000,000.00 € for any entered or imported amount (BR-30) |
| 2026-12-05 | Backfill window | At most 10 years before the day the subscription is added (FR-27, BR-31) |

**Open questions**

- [ ] Visual identity: palette, typography and component look. To be discussed separately.
- [ ] Exact versions and CI platform. Decided 2026-11-12, recorded in the SDD (Node 26, TypeScript 6.0, Python 3.14, Java 25, Spring Boot 4.1.1, GitHub Actions).
