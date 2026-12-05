import type { components } from "@subtrack/contract";

import type { ApiClient } from "../support/api";
import { setClock } from "../support/clock";
import { expect, test } from "../support/fixtures";
import { expectProblem, type ValidationIssue } from "../support/problems";
import {
  createSubscription,
  getSubscription,
  monthly,
  schedule,
  SUBSCRIPTIONS,
} from "../support/subscriptions";

type PriceChange = components["schemas"]["PriceChange"];

const NOW = Temporal.Instant.from("2026-03-15T10:00:00.123Z");
const LATER = Temporal.Instant.from("2026-04-25T08:00:00.456Z");

test.beforeEach(async ({ api }) => {
  await setClock(api, NOW);
});

async function addPrice(
  api: ApiClient,
  id: number,
  body: components["schemas"]["PriceChangeCreate"],
): Promise<PriceChange> {
  const { data, response } = await api.POST("/subscriptions/{id}/prices", {
    params: { path: { id } },
    body,
  });
  expect(response.status, "POST /subscriptions/{id}/prices").toBe(201);
  return data as PriceChange;
}

async function history(api: ApiClient, id: number): Promise<string[]> {
  const { data, response } = await api.GET("/subscriptions/{id}/prices", {
    params: { path: { id } },
  });
  expect(response.status).toBe(200);
  return (data?.items ?? []).map(
    (entry) => `${entry.effective_from} ${String(entry.price_cents)}`,
  );
}

test("FR-6 a subscription starts its price history with its price on the anchor date", async ({
  api,
}) => {
  const created = await createSubscription(api, monthly);

  const { data } = await api.GET("/subscriptions/{id}/prices", {
    params: { path: { id: created.id } },
  });

  expect(data?.items).toEqual([
    {
      id: expect.any(Number),
      subscription_id: created.id,
      price_cents: 1199,
      effective_from: "2026-01-10",
      created_at: "2026-03-15T10:00:00.123Z",
    },
  ]);
});

test("FR-6 FR-7 BR-8 BR-9 a price change between two expected payments reprices only the later one", async ({
  api,
}) => {
  const created = await createSubscription(api, monthly);

  const change = await addPrice(api, created.id, {
    price_cents: 1299,
    effective_from: "2026-04-20",
  });

  expect(change).toEqual({
    id: expect.any(Number),
    subscription_id: created.id,
    price_cents: 1299,
    effective_from: "2026-04-20",
    created_at: "2026-03-15T10:00:00.123Z",
  });
  expect(await history(api, created.id)).toEqual([
    "2026-01-10 1199",
    "2026-04-20 1299",
  ]);
  expect(await schedule(api, created.id)).toEqual([
    "2026-04-10 expected scheduled 1199",
    "2026-05-10 expected scheduled 1299",
  ]);
  expect(await getSubscription(api, created.id)).toMatchObject({
    price_cents: 1199,
    monthly_equivalent_cents: 1199,
  });

  await setClock(api, LATER);

  expect(await getSubscription(api, created.id)).toMatchObject({
    price_cents: 1299,
    monthly_equivalent_cents: 1299,
    yearly_equivalent_cents: 15588,
  });
});

test("FR-6 a price change already in force is the current price at once", async ({
  api,
}) => {
  const created = await createSubscription(api, monthly);

  await addPrice(api, created.id, {
    price_cents: 1299,
    effective_from: "2026-03-01",
  });

  expect(await getSubscription(api, created.id)).toMatchObject({
    price_cents: 1299,
    updated_at: "2026-03-15T10:00:00.123Z",
  });
  expect(await schedule(api, created.id)).toEqual([
    "2026-04-10 expected scheduled 1299",
    "2026-05-10 expected scheduled 1299",
  ]);
});

test("BR-9 a price change never touches settled payments", async ({ api }) => {
  const created = await createSubscription(api, { ...monthly, backfill: true });

  await addPrice(api, created.id, {
    price_cents: 1299,
    effective_from: "2026-01-15",
  });

  expect(await schedule(api, created.id)).toEqual([
    "2026-01-10 paid backfill 1199",
    "2026-02-10 paid backfill 1199",
    "2026-03-10 paid backfill 1199",
    "2026-04-10 expected scheduled 1299",
    "2026-05-10 expected scheduled 1299",
  ]);
});

test("FR-6 a second price on the same date is a conflict", async ({
  api,
  request,
}) => {
  const created = await createSubscription(api, monthly);

  const response = await request.post(
    `${SUBSCRIPTIONS}/${String(created.id)}/prices`,
    { data: { price_cents: 999, effective_from: "2026-01-10" } },
  );

  await expectProblem(response, "price-change-exists", 409);
  expect(await history(api, created.id)).toEqual(["2026-01-10 1199"]);
});

const priceIssues: [string, object, ValidationIssue[]][] = [
  [
    "an empty body",
    {},
    [
      { location: "body", pointer: "/effective_from", code: "required" },
      { location: "body", pointer: "/price_cents", code: "required" },
    ],
  ],
  [
    "a negative price and a malformed date",
    { price_cents: -1, effective_from: "2026-13-01" },
    [
      { location: "body", pointer: "/effective_from", code: "format" },
      {
        location: "body",
        pointer: "/price_cents",
        code: "minimum",
        params: { minimum: 0 },
      },
    ],
  ],
  [
    "a price above 1,000,000.00 €",
    { price_cents: 100_000_001, effective_from: "2026-03-01" },
    [
      {
        location: "body",
        pointer: "/price_cents",
        code: "maximum",
        params: { maximum: 100_000_000 },
      },
    ],
  ],
  [
    "a date before the anchor date",
    { price_cents: 999, effective_from: "2026-01-09" },
    [{ location: "body", pointer: "/effective_from", code: "invalid" }],
  ],
];

for (const [label, body, issues] of priceIssues) {
  test(`FR-6 a price change with ${label} is a validation error`, async ({
    api,
    request,
  }) => {
    const created = await createSubscription(api, monthly);

    const response = await request.post(
      `${SUBSCRIPTIONS}/${String(created.id)}/prices`,
      { data: body },
    );

    expect(await expectProblem(response, "validation-error", 422)).toEqual(
      issues,
    );
    expect(await history(api, created.id)).toEqual(["2026-01-10 1199"]);
  });
}

test("the price history of an unknown subscription is not found", async ({
  request,
}) => {
  const url = `${SUBSCRIPTIONS}/999999/prices`;

  await expectProblem(await request.get(url), "not-found", 404);
  await expectProblem(
    await request.post(url, {
      data: { price_cents: 999, effective_from: "2026-03-01" },
    }),
    "not-found",
    404,
  );
});
