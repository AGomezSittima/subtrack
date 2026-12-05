import type { ApiClient } from "../support/api";
import { setClock } from "../support/clock";
import { expect, test } from "../support/fixtures";
import { expectProblem, type ValidationIssue } from "../support/problems";
import {
  changeStatus,
  createSubscription,
  getSubscription,
  monthly,
  payments,
  schedule,
  type Subscription,
  SUBSCRIPTIONS,
} from "../support/subscriptions";

const NOW = Temporal.Instant.from("2026-03-15T10:00:00.123Z");
const LATER = Temporal.Instant.from("2026-04-20T08:00:00.456Z");

test.beforeEach(async ({ api }) => {
  await setClock(api, NOW);
});

async function list(
  api: ApiClient,
  query: {
    status?: Subscription["status"];
    category?: Subscription["category"];
    archived?: boolean;
    sort?: "next_renewal" | "cost" | "name";
  } = {},
): Promise<string[]> {
  const { data, response } = await api.GET("/subscriptions", {
    params: { query },
  });
  expect(response.status).toBe(200);
  return (data?.items ?? []).map((item) => item.name);
}

test("FR-1 BR-6 BR-8 a new subscription gets expected payments from its creation day up to the horizon", async ({
  api,
}) => {
  const created = await createSubscription(api, {
    ...monthly,
    plan_name: "Premium",
    payment_method: "Visa",
    website: "https://spotify.com",
    notes: "Family",
  });

  expect(created).toMatchObject({
    name: "Spotify",
    category: "music",
    plan_name: "Premium",
    price_cents: 1199,
    interval_count: 1,
    interval_unit: "month",
    anchor_date: "2026-01-10",
    status: "active",
    trial_end_date: null,
    cancelled_at: null,
    paused_at: null,
    ends_on: null,
    payment_method: "Visa",
    auto_confirm: false,
    reminders_enabled: true,
    reminder_days: null,
    website: "https://spotify.com",
    cancel_url: null,
    notes: "Family",
    archived_at: null,
    next_renewal_date: "2026-04-10",
    monthly_equivalent_cents: 1199,
    yearly_equivalent_cents: 14388,
    payment_count: 2,
    total_paid_cents: 0,
    created_at: "2026-03-15T10:00:00.123Z",
    updated_at: "2026-03-15T10:00:00.123Z",
  });
  expect(await getSubscription(api, created.id)).toEqual(created);
  expect(await schedule(api, created.id)).toEqual([
    "2026-04-10 expected scheduled 1199",
    "2026-05-10 expected scheduled 1199",
  ]);
});

test("FR-27 a backfill records every billing date before the creation day as paid", async ({
  api,
}) => {
  const created = await createSubscription(api, { ...monthly, backfill: true });

  expect(await schedule(api, created.id)).toEqual([
    "2026-01-10 paid backfill 1199",
    "2026-02-10 paid backfill 1199",
    "2026-03-10 paid backfill 1199",
    "2026-04-10 expected scheduled 1199",
    "2026-05-10 expected scheduled 1199",
  ]);
  const backfilled = (await payments(api, created.id)).slice(0, 3);
  expect(
    backfilled.map((payment) => [payment.paid_cents, payment.paid_date]),
  ).toEqual([
    [1199, "2026-01-10"],
    [1199, "2026-02-10"],
    [1199, "2026-03-10"],
  ]);
});

test("FR-27 BR-31 a backfill reaches back at most 10 years, and an older anchor date is still valid without one", async ({
  api,
  request,
}) => {
  const oldest = await createSubscription(api, {
    ...monthly,
    anchor_date: "2016-03-15",
    backfill: true,
  });
  const tooOld = await request.post(SUBSCRIPTIONS, {
    data: { ...monthly, anchor_date: "2016-03-14", backfill: true },
  });
  const withoutBackfill = await createSubscription(api, {
    ...monthly,
    name: "Tidal",
    anchor_date: "2016-03-14",
  });

  expect(oldest.payment_count).toBe(122);
  expect(await expectProblem(tooOld, "validation-error", 422)).toEqual([
    { location: "body", pointer: "/backfill", code: "invalid" },
  ]);
  expect(withoutBackfill.payment_count).toBe(2);
});

test("BR-1 BR-6 a daily plan anchored in year 1 is planned, edited and listed like a recent one", async ({
  api,
}) => {
  const created = await createSubscription(api, {
    ...monthly,
    interval_unit: "day",
    anchor_date: "0001-01-01",
  });

  const { data } = await api.PATCH("/subscriptions/{id}", {
    params: { path: { id: created.id } },
    body: { auto_confirm: true },
  });

  expect(created).toMatchObject({
    next_renewal_date: "2026-03-15",
    payment_count: 61,
  });
  expect(data).toMatchObject({ auto_confirm: true, payment_count: 61 });
  expect(await list(api)).toEqual(["Spotify"]);
});

test("BR-31 on the 29th of February the backfill window starts on the 28th, 10 years earlier", async ({
  api,
  request,
}) => {
  await setClock(api, Temporal.Instant.from("2028-02-29T10:00:00.000Z"));

  const oldest = await request.post(SUBSCRIPTIONS, {
    data: { ...monthly, anchor_date: "2018-02-28", backfill: true },
  });
  const tooOld = await request.post(SUBSCRIPTIONS, {
    data: { ...monthly, anchor_date: "2018-02-27", backfill: true },
  });

  expect(oldest.status()).toBe(201);
  expect(await expectProblem(tooOld, "validation-error", 422)).toEqual([
    { location: "body", pointer: "/backfill", code: "invalid" },
  ]);
});

test("FR-29 a subscription reports how many payments and how much paid spend deleting it removes", async ({
  api,
  request,
}) => {
  const created = await createSubscription(api, { ...monthly, backfill: true });

  expect(created).toMatchObject({ payment_count: 5, total_paid_cents: 3597 });

  const response = await request.delete(
    `${SUBSCRIPTIONS}/${String(created.id)}`,
  );

  expect(response.status()).toBe(204);
  await expectProblem(
    await request.get(`${SUBSCRIPTIONS}/${String(created.id)}`),
    "not-found",
    404,
  );
  expect(await payments(api, created.id)).toEqual([]);
});

test("BR-28 a trial needs an end date", async ({ request }) => {
  const missing = await request.post(SUBSCRIPTIONS, {
    data: { ...monthly, status: "trial" },
  });
  const nullDate = await request.post(SUBSCRIPTIONS, {
    data: { ...monthly, status: "trial", trial_end_date: null },
  });

  expect(await expectProblem(missing, "validation-error", 422)).toEqual([
    { location: "body", pointer: "/trial_end_date", code: "required" },
  ]);
  expect(await expectProblem(nullDate, "validation-error", 422)).toEqual([
    { location: "body", pointer: "/trial_end_date", code: "type" },
  ]);
});

test("BR-28 a trial's end date can't be cleared, and an active subscription's can", async ({
  api,
  request,
}) => {
  const trial = await createSubscription(api, {
    ...monthly,
    status: "trial",
    trial_end_date: "2026-04-01",
  });
  const active = await createSubscription(api, {
    ...monthly,
    name: "Tidal",
    trial_end_date: "2026-03-01",
  });

  const cleared = await request.patch(`${SUBSCRIPTIONS}/${String(trial.id)}`, {
    data: { trial_end_date: null },
  });
  const { data } = await api.PATCH("/subscriptions/{id}", {
    params: { path: { id: active.id } },
    body: { trial_end_date: null },
  });

  expect(await expectProblem(cleared, "validation-error", 422)).toEqual([
    { location: "body", pointer: "/trial_end_date", code: "invalid" },
  ]);
  expect(data?.trial_end_date).toBeNull();
});

test("BR-12 a trial that already ended is created active", async ({ api }) => {
  const created = await createSubscription(api, {
    ...monthly,
    status: "trial",
    trial_end_date: "2026-03-01",
  });

  expect(created.status).toBe("active");
});

test("FR-3 BR-10 pausing removes the expected payments after the pause, and resuming generates from that day on", async ({
  api,
}) => {
  const created = await createSubscription(api, monthly);

  const paused = await changeStatus(api, created.id, { status: "paused" });

  expect(paused).toMatchObject({
    status: "paused",
    paused_at: "2026-03-15",
    next_renewal_date: null,
    payment_count: 0,
  });
  expect(await schedule(api, created.id)).toEqual([]);

  await setClock(api, LATER);
  const resumed = await changeStatus(api, created.id, { status: "active" });

  expect(resumed).toMatchObject({
    status: "active",
    paused_at: null,
    resumed_on: "2026-04-20",
    next_renewal_date: "2026-05-10",
  });
  expect(await schedule(api, created.id)).toEqual([
    "2026-05-10 expected scheduled 1199",
    "2026-06-10 expected scheduled 1199",
  ]);
});

test("FR-3 BR-10 a pause dated in the past keeps the payments due up to that day", async ({
  api,
}) => {
  const created = await createSubscription(api, monthly);
  await setClock(api, LATER);

  await changeStatus(api, created.id, { status: "paused", date: "2026-04-12" });

  expect(await schedule(api, created.id)).toEqual([
    "2026-04-10 expected scheduled 1199",
  ]);
});

test("FR-3 BR-10 cancelling with an ends on date keeps the payments due before it", async ({
  api,
}) => {
  const created = await createSubscription(api, monthly);

  const cancelled = await changeStatus(api, created.id, {
    status: "cancelled",
    ends_on: "2026-04-30",
  });

  expect(cancelled).toMatchObject({
    status: "cancelled",
    cancelled_at: "2026-03-15",
    ends_on: "2026-04-30",
    next_renewal_date: "2026-04-10",
  });
  expect(await schedule(api, created.id)).toEqual([
    "2026-04-10 expected scheduled 1199",
  ]);
});

test("FR-3 BR-10 ends on defaults to the next billing date after the cancellation", async ({
  api,
}) => {
  const created = await createSubscription(api, monthly);

  const cancelled = await changeStatus(api, created.id, {
    status: "cancelled",
    date: "2026-03-10",
  });

  expect(cancelled).toMatchObject({
    cancelled_at: "2026-03-10",
    ends_on: "2026-04-10",
    next_renewal_date: null,
  });
  expect(await schedule(api, created.id)).toEqual([]);
});

test("FR-3 BR-10 an earlier ends on removes the payments on or after it", async ({
  api,
}) => {
  const created = await createSubscription(api, monthly);
  await changeStatus(api, created.id, {
    status: "cancelled",
    ends_on: "2026-06-01",
  });

  const { data } = await api.PATCH("/subscriptions/{id}", {
    params: { path: { id: created.id } },
    body: { ends_on: "2026-04-10" },
  });

  expect(data?.ends_on).toBe("2026-04-10");
  expect(await schedule(api, created.id)).toEqual([]);
});

test("FR-3 BR-10 reactivating a cancelled subscription generates from the reactivation day", async ({
  api,
}) => {
  const created = await createSubscription(api, monthly);
  await changeStatus(api, created.id, { status: "cancelled" });
  await setClock(api, LATER);

  const reactivated = await changeStatus(api, created.id, { status: "active" });

  expect(reactivated).toMatchObject({
    status: "active",
    cancelled_at: null,
    ends_on: null,
    resumed_on: "2026-04-20",
  });
  expect(await schedule(api, created.id)).toEqual([
    "2026-05-10 expected scheduled 1199",
    "2026-06-10 expected scheduled 1199",
  ]);
});

test("FR-3 activating a trial keeps its payments", async ({ api }) => {
  const trial = await createSubscription(api, {
    ...monthly,
    status: "trial",
    trial_end_date: "2026-04-01",
  });

  const activated = await changeStatus(api, trial.id, { status: "active" });

  expect(activated).toMatchObject({ status: "active", resumed_on: null });
  expect(await schedule(api, trial.id)).toEqual([
    "2026-04-10 expected scheduled 1199",
    "2026-05-10 expected scheduled 1199",
  ]);
});

const statusIssues: [string, object, ValidationIssue[]][] = [
  [
    "a date after today",
    { status: "paused", date: "2026-03-16" },
    [{ location: "body", pointer: "/date", code: "invalid" }],
  ],
  [
    "a date with active",
    { status: "active", date: "2026-03-15" },
    [{ location: "body", pointer: "/date", code: "invalid" }],
  ],
  [
    "ends on before the cancellation",
    { status: "cancelled", date: "2026-03-10", ends_on: "2026-03-09" },
    [{ location: "body", pointer: "/ends_on", code: "invalid" }],
  ],
  [
    "ends on with a pause",
    { status: "paused", ends_on: "2026-04-01" },
    [{ location: "body", pointer: "/ends_on", code: "invalid" }],
  ],
  [
    "an unknown status and a malformed date",
    { status: "trial", date: "2026-02-30" },
    [
      { location: "body", pointer: "/date", code: "format" },
      { location: "body", pointer: "/status", code: "enum" },
    ],
  ],
];

for (const [label, body, issues] of statusIssues) {
  test(`FR-3 a status change with ${label} is a validation error`, async ({
    api,
    request,
  }) => {
    const created = await createSubscription(api, monthly);

    const response = await request.post(
      `${SUBSCRIPTIONS}/${String(created.id)}/status`,
      { data: body },
    );

    expect(await expectProblem(response, "validation-error", 422)).toEqual(
      issues,
    );
    expect(await getSubscription(api, created.id)).toEqual(created);
  });
}

test("FR-3 a status change the current status doesn't allow is a conflict", async ({
  api,
  request,
}) => {
  const created = await createSubscription(api, monthly);
  const url = `${SUBSCRIPTIONS}/${String(created.id)}/status`;

  const active = await request.post(url, { data: { status: "active" } });
  await changeStatus(api, created.id, { status: "cancelled" });
  const paused = await request.post(url, { data: { status: "paused" } });

  await expectProblem(active, "invalid-status-transition", 409);
  await expectProblem(paused, "invalid-status-transition", 409);
});

test("FR-28 BR-27 archiving removes the future expected payments, and unarchiving generates from that day", async ({
  api,
}) => {
  const created = await createSubscription(api, { ...monthly, backfill: true });

  const { data: archived } = await api.POST("/subscriptions/{id}/archive", {
    params: { path: { id: created.id } },
  });

  expect(archived).toMatchObject({
    archived_at: "2026-03-15T10:00:00.123Z",
    next_renewal_date: null,
  });
  expect(await schedule(api, created.id)).toEqual([
    "2026-01-10 paid backfill 1199",
    "2026-02-10 paid backfill 1199",
    "2026-03-10 paid backfill 1199",
  ]);
  expect(await list(api)).toEqual([]);
  expect(await list(api, { archived: true })).toEqual(["Spotify"]);

  await setClock(api, LATER);
  const { data: again } = await api.POST("/subscriptions/{id}/archive", {
    params: { path: { id: created.id } },
  });
  expect(again?.archived_at).toBe("2026-03-15T10:00:00.123Z");

  const { data: unarchived } = await api.POST("/subscriptions/{id}/unarchive", {
    params: { path: { id: created.id } },
  });

  expect(unarchived).toMatchObject({
    archived_at: null,
    unarchived_on: "2026-04-20",
    next_renewal_date: "2026-05-10",
  });
  expect(await schedule(api, created.id)).toEqual([
    "2026-01-10 paid backfill 1199",
    "2026-02-10 paid backfill 1199",
    "2026-03-10 paid backfill 1199",
    "2026-05-10 expected scheduled 1199",
    "2026-06-10 expected scheduled 1199",
  ]);
  expect(await list(api)).toEqual(["Spotify"]);
});

test("FR-1 BR-29 a new anchor date replaces the expected payments while nothing is settled", async ({
  api,
}) => {
  const created = await createSubscription(api, monthly);

  const { data } = await api.PATCH("/subscriptions/{id}", {
    params: { path: { id: created.id } },
    body: { anchor_date: "2026-01-20" },
  });

  expect(data).toMatchObject({
    anchor_date: "2026-01-20",
    next_renewal_date: "2026-03-20",
  });
  expect(await schedule(api, created.id)).toEqual([
    "2026-03-20 expected scheduled 1199",
    "2026-04-20 expected scheduled 1199",
  ]);
});

test("FR-1 BR-29 the anchor date and interval are locked once a payment is settled", async ({
  api,
  request,
}) => {
  const created = await createSubscription(api, { ...monthly, backfill: true });
  const url = `${SUBSCRIPTIONS}/${String(created.id)}`;

  const changed = await request.patch(url, {
    data: {
      anchor_date: "2026-01-20",
      interval_count: 1,
      interval_unit: "year",
    },
  });
  const same = await request.patch(url, {
    data: { anchor_date: "2026-01-10", interval_unit: "month", name: "Tidal" },
  });

  expect(await expectProblem(changed, "validation-error", 422)).toEqual([
    { location: "body", pointer: "/anchor_date", code: "invalid" },
    { location: "body", pointer: "/interval_unit", code: "invalid" },
  ]);
  expect(same.status()).toBe(200);
});

test("BR-29 the anchor date can't move before the first price", async ({
  api,
  request,
}) => {
  const created = await createSubscription(api, monthly);

  const response = await request.patch(
    `${SUBSCRIPTIONS}/${String(created.id)}`,
    { data: { anchor_date: "2026-01-09" } },
  );

  expect(await expectProblem(response, "validation-error", 422)).toEqual([
    { location: "body", pointer: "/anchor_date", code: "invalid" },
  ]);
});

test("FR-1 an edit changes only the fields sent and can clear the nullable ones", async ({
  api,
}) => {
  const created = await createSubscription(api, {
    ...monthly,
    plan_name: "Premium",
    reminder_days: 5,
  });
  await setClock(api, LATER);

  const { data } = await api.PATCH("/subscriptions/{id}", {
    params: { path: { id: created.id } },
    body: { name: "Spotify Duo", plan_name: null, reminder_days: null },
  });

  expect(data).toEqual({
    ...created,
    name: "Spotify Duo",
    plan_name: null,
    reminder_days: null,
    next_renewal_date: "2026-05-10",
    payment_count: 3,
    updated_at: "2026-04-20T08:00:00.456Z",
  });
});

test("FR-15 turning reminders off keeps the subscription's lead time", async ({
  api,
}) => {
  const created = await createSubscription(api, {
    ...monthly,
    reminder_days: 7,
  });

  const { data } = await api.PATCH("/subscriptions/{id}", {
    params: { path: { id: created.id } },
    body: { reminders_enabled: false },
  });

  expect(data).toMatchObject({ reminders_enabled: false, reminder_days: 7 });
});

test("FR-1 an edit with no fields or a cancelled-only field is a validation error", async ({
  api,
  request,
}) => {
  const created = await createSubscription(api, monthly);
  const url = `${SUBSCRIPTIONS}/${String(created.id)}`;

  const empty = await request.patch(url, { data: {} });
  const endsOn = await request.patch(url, { data: { ends_on: "2026-04-01" } });
  const nullName = await request.patch(url, { data: { name: null } });

  expect(await expectProblem(empty, "validation-error", 422)).toEqual([
    { location: "body", pointer: "", code: "required" },
  ]);
  expect(await expectProblem(endsOn, "validation-error", 422)).toEqual([
    { location: "body", pointer: "/ends_on", code: "invalid" },
  ]);
  expect(await expectProblem(nullName, "validation-error", 422)).toEqual([
    { location: "body", pointer: "/name", code: "type" },
  ]);
});

const createIssues: [string, object, ValidationIssue[]][] = [
  [
    "an empty body",
    {},
    [
      { location: "body", pointer: "/anchor_date", code: "required" },
      { location: "body", pointer: "/category", code: "required" },
      { location: "body", pointer: "/interval_count", code: "required" },
      { location: "body", pointer: "/interval_unit", code: "required" },
      { location: "body", pointer: "/name", code: "required" },
      { location: "body", pointer: "/price_cents", code: "required" },
    ],
  ],
  [
    "out-of-range numbers, an unknown category and a malformed date",
    {
      ...monthly,
      price_cents: -1,
      interval_count: 367,
      category: "games",
      anchor_date: "2026-02-30",
      reminder_days: 366,
    },
    [
      { location: "body", pointer: "/anchor_date", code: "format" },
      { location: "body", pointer: "/category", code: "enum" },
      {
        location: "body",
        pointer: "/interval_count",
        code: "maximum",
        params: { maximum: 366 },
      },
      {
        location: "body",
        pointer: "/price_cents",
        code: "minimum",
        params: { minimum: 0 },
      },
      {
        location: "body",
        pointer: "/reminder_days",
        code: "maximum",
        params: { maximum: 365 },
      },
    ],
  ],
  [
    "a price above 1,000,000.00 €",
    { ...monthly, price_cents: 100_000_001 },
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
    "a status that a new subscription can't have",
    { ...monthly, status: "paused" },
    [{ location: "body", pointer: "/status", code: "enum" }],
  ],
  [
    "web addresses that aren't http or contain a non-breaking space",
    {
      ...monthly,
      website: "ftp://spotify.com",
      cancel_url: "https://spotify.com/a b",
    },
    [
      { location: "body", pointer: "/cancel_url", code: "pattern" },
      { location: "body", pointer: "/website", code: "pattern" },
    ],
  ],
  [
    "a name with surrounding spaces",
    { ...monthly, name: " Spotify" },
    [{ location: "body", pointer: "/name", code: "pattern" }],
  ],
  [
    "an unknown catalogue service",
    { ...monthly, catalog_service_id: 999999 },
    [{ location: "body", pointer: "/catalog_service_id", code: "invalid" }],
  ],
];

for (const [label, body, issues] of createIssues) {
  test(`FR-1 creating with ${label} is a validation error`, async ({
    request,
  }) => {
    const response = await request.post(SUBSCRIPTIONS, { data: body });

    expect(await expectProblem(response, "validation-error", 422)).toEqual(
      issues,
    );
  });
}

test("FR-1 creating with an unknown property is a validation error", async ({
  request,
}) => {
  const response = await request.post(SUBSCRIPTIONS, {
    data: { ...monthly, price: 1199 },
  });

  expect(await expectProblem(response, "validation-error", 422)).toEqual([
    { location: "body", pointer: "/price", code: "unknown_property" },
  ]);
});

test("BR-30 BR-22 the largest price on a daily plan keeps every derived amount exact", async ({
  api,
}) => {
  const created = await createSubscription(api, {
    ...monthly,
    price_cents: 100_000_000,
    interval_unit: "day",
    anchor_date: "2025-03-15",
    backfill: true,
  });

  expect(created).toMatchObject({
    monthly_equivalent_cents: 3_041_666_667,
    yearly_equivalent_cents: 36_500_000_000,
    payment_count: 426,
    total_paid_cents: 36_500_000_000,
  });
});

test("FR-2 a subscription can link to a catalogue service", async ({ api }) => {
  const { data } = await api.GET("/catalog", {
    params: { query: { q: "Spotify" } },
  });
  const spotify = data?.items.find((entry) => entry.name === "Spotify");
  expect(spotify).toBeDefined();

  const created = await createSubscription(api, {
    ...monthly,
    catalog_service_id: spotify?.id ?? null,
  });

  expect(created.catalog_service_id).toBe(spotify?.id);
});

test("an unknown subscription is not found by every operation", async ({
  request,
}) => {
  const url = `${SUBSCRIPTIONS}/999999`;

  const responses = [
    await request.get(url),
    await request.patch(url, { data: { name: "Tidal" } }),
    await request.delete(url),
    await request.post(`${url}/status`, { data: { status: "paused" } }),
    await request.post(`${url}/archive`),
    await request.post(`${url}/unarchive`),
  ];

  for (const response of responses) {
    await expectProblem(response, "not-found", 404);
  }
});

async function seedForListing(api: ApiClient): Promise<void> {
  await createSubscription(api, {
    ...monthly,
    name: "netflix",
    category: "video",
    price_cents: 1299,
    anchor_date: "2026-03-20",
  });
  await createSubscription(api, {
    ...monthly,
    name: "Proton",
    category: "software",
    price_cents: 11988,
    interval_unit: "year",
    anchor_date: "2025-05-01",
  });
  const gym = await createSubscription(api, {
    ...monthly,
    name: "Gym",
    category: "other",
    price_cents: 3500,
    anchor_date: "2026-01-01",
  });
  await changeStatus(api, gym.id, { status: "paused" });
  await createSubscription(api, {
    ...monthly,
    name: "Spotify",
    anchor_date: "2026-03-01",
  });
}

test("FR-5 the list sorts by next renewal by default, with no renewal last", async ({
  api,
}) => {
  await seedForListing(api);

  expect(await list(api)).toEqual(["netflix", "Spotify", "Proton", "Gym"]);
  expect(await list(api, { sort: "next_renewal" })).toEqual([
    "netflix",
    "Spotify",
    "Proton",
    "Gym",
  ]);
});

test("FR-5 the list sorts by monthly-equivalent cost, highest first", async ({
  api,
}) => {
  await seedForListing(api);

  expect(await list(api, { sort: "cost" })).toEqual([
    "Gym",
    "netflix",
    "Spotify",
    "Proton",
  ]);
});

test("FR-5 the list sorts by name, ignoring case", async ({ api }) => {
  await seedForListing(api);

  expect(await list(api, { sort: "name" })).toEqual([
    "Gym",
    "netflix",
    "Proton",
    "Spotify",
  ]);
});

test("FR-5 the list filters by status and category", async ({ api }) => {
  await seedForListing(api);

  expect(await list(api, { status: "paused" })).toEqual(["Gym"]);
  expect(await list(api, { status: "active", category: "music" })).toEqual([
    "Spotify",
  ]);
  expect(await list(api, { category: "news" })).toEqual([]);
});

test("FR-5 an unknown filter or sort is a validation error", async ({
  request,
}) => {
  const response = await request.get(
    `${SUBSCRIPTIONS}?status=archived&sort=price&category=music`,
  );

  expect(await expectProblem(response, "validation-error", 422)).toEqual([
    { location: "query", pointer: "/sort", code: "enum" },
    { location: "query", pointer: "/status", code: "enum" },
  ]);
});
