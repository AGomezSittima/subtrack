import type { ApiClient } from "../support/api";
import { setClock } from "../support/clock";
import { expect, test } from "../support/fixtures";
import {
  changeStatus,
  createSubscription,
  monthly,
} from "../support/subscriptions";
import { present, READ_AT, readSubscriptions, saveState } from "./state";

test("writes catalogue and subscription data for the other backend to read", async ({
  api,
}) => {
  const gymId = await writeCatalog(api);
  await writeSubscriptions(api, gymId);

  await setClock(api, READ_AT);
  const { data: health } = await api.GET("/health");
  const { data: catalog } = await api.GET("/catalog", {
    params: { query: { include_hidden: true } },
  });
  const { data: visible } = await api.GET("/catalog");
  expect(catalog?.items).toHaveLength(55);
  expect(visible?.items).toHaveLength(54);
  const subscriptions = await readSubscriptions(api);
  expect(subscriptions.active.items).toHaveLength(4);
  expect(subscriptions.archived.items).toHaveLength(1);
  saveState({
    writer: present(health).backend,
    catalog: present(catalog),
    visible: present(visible),
    subscriptions,
  });
});

async function writeCatalog(api: ApiClient): Promise<number> {
  await setClock(api, Temporal.Instant.from("2026-11-23T10:00:00.123Z"));
  const gym = await api.POST("/catalog", {
    body: {
      name: "Gym ñ",
      domain: "gym.example",
      category: "other",
      plans: [
        {
          plan: "Monthly",
          price_cents: 3500,
          interval_count: 1,
          interval_unit: "month",
        },
        { plan: "Yearly", interval_count: 1, interval_unit: "year" },
      ],
    },
  });
  const temporary = await api.POST("/catalog", {
    body: { name: "Temporary", category: "news", plans: [] },
  });
  expect([gym.response.status, temporary.response.status]).toEqual([201, 201]);

  await setClock(api, Temporal.Instant.from("2026-11-24T08:30:00.456Z"));
  const { data: spotify } = await api.GET("/catalog", {
    params: { query: { q: "spotify" } },
  });
  const { data: netflix } = await api.GET("/catalog", {
    params: { query: { q: "netflix" } },
  });
  const edits = await Promise.all([
    api.PATCH("/catalog/{id}", {
      params: { path: { id: spotify?.items[0]?.id ?? 0 } },
      body: {
        name: "Spotify Premium",
        plans: [
          {
            plan: "Premium Individual",
            price_cents: 1199,
            interval_count: 1,
            interval_unit: "month",
          },
        ],
      },
    }),
    api.PATCH("/catalog/{id}", {
      params: { path: { id: netflix?.items[0]?.id ?? 0 } },
      body: { hidden: true, domain: null },
    }),
    api.DELETE("/catalog/{id}", {
      params: { path: { id: temporary.data?.id ?? 0 } },
    }),
  ]);
  expect(edits.map(({ response }) => response.status)).toEqual([200, 200, 204]);
  return present(gym.data).id;
}

async function writeSubscriptions(
  api: ApiClient,
  gymId: number,
): Promise<void> {
  await setClock(api, Temporal.Instant.from("2026-11-25T09:15:00.789Z"));
  const spotify = await createSubscription(api, {
    ...monthly,
    name: "Spotify ñ",
    anchor_date: "2026-08-31",
    payment_method: "Visa ··4417",
    reminder_days: 5,
    backfill: true,
  });
  const gym = await createSubscription(api, {
    ...monthly,
    catalog_service_id: gymId,
    name: "Gym ñ",
    category: "other",
    plan_name: "Monthly",
    price_cents: 3500,
    anchor_date: "2026-11-30",
    auto_confirm: true,
    website: "https://gym.example",
  });
  const proton = await createSubscription(api, {
    ...monthly,
    name: "Proton",
    category: "vpn",
    price_cents: 9999,
    interval_unit: "year",
    anchor_date: "2026-01-15",
    status: "trial",
    trial_end_date: "2026-12-15",
    notes: "Line one\nline two",
  });
  const news = await createSubscription(api, {
    ...monthly,
    name: "news",
    category: "news",
    price_cents: 799,
    interval_count: 2,
    interval_unit: "week",
    anchor_date: "2026-11-02",
    reminders_enabled: false,
  });
  const radio = await createSubscription(api, {
    ...monthly,
    name: "Radio",
    price_cents: 500,
    anchor_date: "2026-10-05",
  });

  const changes = await Promise.all([
    api.POST("/subscriptions/{id}/prices", {
      params: { path: { id: spotify.id } },
      body: { price_cents: 1299, effective_from: "2026-12-20" },
    }),
    api.POST("/subscriptions/{id}/prices", {
      params: { path: { id: gym.id } },
      body: { price_cents: 3200, effective_from: "2026-12-30" },
    }),
  ]);
  expect(changes.map(({ response }) => response.status)).toEqual([201, 201]);
  await changeStatus(api, news.id, {
    status: "cancelled",
    ends_on: "2027-01-01",
  });
  await changeStatus(api, proton.id, { status: "paused" });
  const archived = await api.POST("/subscriptions/{id}/archive", {
    params: { path: { id: radio.id } },
  });
  expect(archived.response.status).toBe(200);
}
