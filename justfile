# Subtrack: single entry point for build, test and run commands.
# Run `just` to list recipes.

set shell := ["bash", "-euo", "pipefail", "-c"]

# Recipes see the same optional .env as Docker Compose (SUBTRACK_PORT, SUBTRACK_DOCS_PORT; see .env.example).
set dotenv-load

# Test stacks use their own Compose project, so they never touch the real `subs-data` volume.
test_compose := "docker compose -p subtrack-test -f docker-compose.yml -f docker-compose.test.yml"

[private]
default:
    @just --list

# Start the stack with one backend (fastapi or spring) on http://127.0.0.1:8080 (or $SUBTRACK_PORT)
up profile:
    @just _check-profile {{ profile }}
    docker compose --profile {{ profile }} up -d --build --wait
    @echo "Subtrack ({{ profile }}) is running at http://127.0.0.1:${SUBTRACK_PORT:-8080}"

# Start the stack with one backend plus the API docs on http://127.0.0.1:8081 (or $SUBTRACK_DOCS_PORT)
dev profile:
    @just _check-profile {{ profile }}
    docker compose --profile {{ profile }} --profile dev up -d --build --wait
    @echo "Subtrack ({{ profile }}) is running at http://127.0.0.1:${SUBTRACK_PORT:-8080}"
    @echo "API docs are at http://127.0.0.1:${SUBTRACK_DOCS_PORT:-8081}"

# Stop the stack; data stays on the volume
down:
    docker compose --profile fastapi --profile spring --profile dev down

# Delete all local data: stop the stack and remove its volume and the test stack's volume
[confirm("This deletes every subscription, setting and passcode on the subs-data volume. Continue?")]
reset-data:
    docker compose --profile fastapi --profile spring --profile dev down --volumes --remove-orphans
    {{ test_compose }} --profile fastapi --profile spring --profile contract --profile dev down --volumes --remove-orphans

# Regenerate types from contract/openapi.yaml
gen:
    pnpm --filter @subtrack/contract run gen

# Write the next migration with the built-ins in db/catalog/catalog.json that no migration inserts yet
catalog-migration:
    pnpm --filter @subtrack/db run catalog-migration

# Lint, format-check and type-check every part
lint: lint-js lint-fastapi lint-spring

[private]
lint-js:
    pnpm exec prettier --check .
    pnpm --recursive --if-present run lint

[private]
lint-fastapi:
    cd backend-fastapi && uv run --locked ruff check .
    cd backend-fastapi && uv run --locked ruff format --check .
    cd backend-fastapi && uv run --locked mypy

[private]
lint-spring:
    cd backend-spring && ./gradlew --quiet spotlessCheck compileJava compileTestJava checkstyleMain checkstyleTest

# Format and auto-fix every part
fmt:
    pnpm exec prettier --write .
    pnpm --recursive --if-present run lint:fix
    cd backend-fastapi && uv run ruff check --fix .
    cd backend-fastapi && uv run ruff format .
    cd backend-spring && ./gradlew --quiet spotlessApply

# All fast checks: static analysis, unit tests, API suite against both backends, cross-backend check
test: lint test-unit (test-api "fastapi") (test-api "spring") test-cross

# Unit tests of every part
test-unit: test-unit-js test-unit-fastapi test-unit-spring

[private]
test-unit-js:
    pnpm --recursive --if-present run test

[private]
test-unit-fastapi:
    cd backend-fastapi && uv run --locked pytest

[private]
test-unit-spring:
    cd backend-spring && ./gradlew --quiet test

# Fail if generated files differ from what the generators produce (used by CI)
[private]
check-generated:
    just gen
    pnpm --filter @subtrack/frontend run build
    git diff --exit-code -- contract/generated frontend/src/routeTree.gen.ts

# Shared API suite and Schemathesis contract checks against one backend (fastapi or spring), in test mode
test-api profile:
    @just _with-test-stack {{ profile }} api "" contract

# Schemathesis contract checks alone against one backend (fastapi or spring)
test-contract profile:
    @just _with-test-stack {{ profile }} "" "" contract

# Write with one backend and read with the other on the same database, in both directions
test-cross:
    #!/usr/bin/env bash
    set -euo pipefail
    compose="{{ test_compose }} --profile fastapi --profile spring"
    state="$(mktemp)"
    cleanup() {
        local status=$?
        if (( status != 0 )); then
            $compose ps --all
            $compose logs --no-color --timestamps
        fi
        $compose down --volumes --remove-orphans
        rm -f "$state"
        exit "$status"
    }
    trap cleanup EXIT
    run() {
        CROSS_STATE="$state" EXPECTED_BACKEND="$2" pnpm --filter @subtrack/e2e exec playwright test --project "$1"
    }
    switch() {
        {{ test_compose }} --profile "$1" stop "api-$1"
        {{ test_compose }} --profile "$2" up -d --build --wait
    }
    {{ test_compose }} --profile fastapi up -d --build --wait
    run cross-write fastapi
    switch fastapi spring
    run cross-read spring
    run cross-write spring
    switch spring fastapi
    run cross-read fastapi

# Full browser suite against both backends
test-e2e: (test-e2e-profile "fastapi") (test-e2e-profile "spring")

# Browser suite against one backend (fastapi or spring)
test-e2e-profile profile:
    @just _with-test-stack {{ profile }} ui

# API docs check against a test stack with the dev profile and one backend (default fastapi)
test-docs profile="fastapi":
    @just _with-test-stack {{ profile }} docs dev

# Install the Playwright browser used by the UI suite
e2e-setup:
    pnpm --filter @subtrack/e2e exec playwright install chromium

[private]
_with-test-stack profile project extra_profile="" contract="":
    #!/usr/bin/env bash
    set -euo pipefail
    just _check-profile {{ profile }}
    compose="{{ test_compose }} --profile {{ profile }}{{ if extra_profile != "" { " --profile " + extra_profile } else { "" } }}"
    # On failure (including a stack that never gets healthy), show why before tearing it down.
    cleanup() {
        local status=$?
        if (( status != 0 )); then
            $compose ps --all
            $compose logs --no-color --timestamps
        fi
        $compose down --volumes --remove-orphans
        exit "$status"
    }
    trap cleanup EXIT
    $compose up -d --build --wait
    if [[ -n "{{ project }}" ]]; then
        EXPECTED_BACKEND={{ profile }} pnpm --filter @subtrack/e2e exec playwright test --project {{ project }}
    fi
    if [[ -n "{{ contract }}" ]]; then
        $compose run --rm schemathesis
    fi

[private]
_check-profile profile:
    @[[ "{{ profile }}" == "fastapi" || "{{ profile }}" == "spring" ]] || { echo "profile must be 'fastapi' or 'spring', got '{{ profile }}'" >&2; exit 1; }
