# Architecture decision records

Short records of decisions that shape Subtrack: what was decided, why, and what it costs. The SRS and SDD describe the system as it is now and are edited in place; ADRs keep the reasoning, so a later change can see what it is undoing.

## When to write one

- A decision changes the SDD or `docs/standards.md` (for example, replacing a pinned stack piece).
- A standard is broken on purpose and the reason should outlast the PR.
- A choice between real alternatives that someone would otherwise ask about later.

Routine work (a new endpoint, a version bump within the same major, a bug fix) does not need one.

## How

1. Copy [`template.md`](template.md) to `NNNN-short-title.md`, with the next free number.
2. Fill it in briefly; link requirement IDs (FR-x, BR-x, NFR-x) and the SDD sections it affects.
3. Update the SRS or SDD in the same PR, and add a row to the index below.

Accepted records are not rewritten. To change a decision, write a new ADR that supersedes the old one, and set the old one's status to `Superseded by NNNN`.

## Index

| ADR | Decision | Status |
| --- | --- | --- |
| [0001](0001-two-interchangeable-backends.md) | Two interchangeable backends behind one contract | Accepted |
| [0002](0002-sqlite-with-flyway-migrations.md) | SQLite file, schema owned by Flyway SQL migrations | Accepted |
| [0003](0003-iso-text-dates-and-timestamps.md) | Dates and timestamps stored as canonical ISO text | Accepted |
| [0004](0004-privacy-lock-scope.md) | The privacy lock is a privacy screen, not data protection | Accepted, amended by 0006 |
| [0005](0005-contract-lint-exceptions.md) | Contract lint exceptions | Accepted |
| [0006](0006-fastapi-lock-middleware.md) | FastAPI enforces the privacy lock in ASGI middleware | Accepted |
| [0007](0007-catalogue-ownership.md) | The catalogue belongs to the user; updates only add built-ins | Accepted |
| [0008](0008-configurable-time-zones.md) | Home and display time zones; "today" comes from the backend | Accepted, amended by 0009 |
| [0009](0009-null-follows-the-device-and-no-blank-text.md) | Null follows the device; optional text is null or non-blank | Accepted, amended by 0010 |
| [0010](0010-trimmed-text.md) | Text is trimmed by the frontend and checked, never changed, by the backends | Accepted |
| [0011](0011-one-error-per-field.md) | One validation error per field, by precedence | Accepted |
| [0012](0012-migrations-squashable-until-first-release.md) | Migrations are squashable until the first release | Accepted |
| [0013](0013-current-price-in-force-today.md) | The current price is the one in force today, computed on read | Accepted |
| [0014](0014-schedule-edits-before-settlement.md) | Anchor date and interval change only before a payment is settled | Accepted |
| [0015](0015-ceiling-on-entered-amounts.md) | A ceiling on entered amounts | Accepted |
| [0016](0016-ten-year-backfill-window.md) | A ten-year backfill window | Accepted |

0001 to 0004 record decisions taken on 2026-11-10, when the SRS and SDD were written, before this log existed.
