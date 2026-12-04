# Database migrations and built-in catalogue

`migrations/` holds the Flyway SQL migrations, the only place the SQLite schema changes. The `migrate` Compose service applies them to `/data/subs.db` on the `subs-data` volume before the backend starts.

- Naming: `V<n>__short_description.sql`. `V1__baseline.sql` is the schema and default settings, `V2__catalog_builtins.sql` the first built-ins. Never edit a migration that has been applied; add a new one. Until the `v1.0.0` tag they may be squashed into a new baseline, with an equivalence check (`docs/adr/0012-migrations-squashable-until-first-release.md`); afterwards they are append-only.
- Money is `INTEGER` cents; dates and timestamps are `TEXT` with `CHECK` constraints on their format.
- Spring runs with Flyway disabled and `ddl-auto=validate`; FastAPI never calls `create_all`.
- Tables are `STRICT`. Every date column uses `CHECK (col GLOB '[0-9][0-9][0-9][0-9]-[0-9][0-9]-[0-9][0-9]' AND date(col) IS col)` and every timestamp column the matching `strftime('%Y-%m-%dT%H:%M:%fZ', col) IS col` check (exact patterns in `docs/sdd.md`, Date and timestamp storage). Copy them as they are; `IS` matters, since a `CHECK` that evaluates to NULL passes.
- Built-in catalogue services live in `catalog/catalog.json` (schema `catalog/catalog.schema.json`). To add services, append entries and run `just catalog-migration`, which writes the next migration with only the new keys. Never edit or remove an entry that is already in a migration: installed apps would never receive the change, and `just lint` fails (`docs/adr/0007-catalogue-ownership.md`).
- `backend-fastapi/tests/integration/test_migrations.py` applies the migrations to a fresh file and checks the constraints; extend it when a migration adds a table or a check.
