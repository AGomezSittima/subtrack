import { expect } from "@playwright/test";
import type { components } from "@subtrack/contract";

import type { ApiClient } from "./api";

export type Subscription = components["schemas"]["Subscription"];
type CreateBody = components["schemas"]["SubscriptionCreate"];
type Defaulted = "status" | "auto_confirm" | "reminders_enabled" | "backfill";
/** The create body as sent: the generated type also requires the fields the server defaults. */
export type SubscriptionCreate = Omit<CreateBody, Defaulted> &
  Partial<Pick<CreateBody, Defaulted>>;
export type Payment = components["schemas"]["Payment"];

export const SUBSCRIPTIONS = "/api/v1/subscriptions";

/** A monthly plan anchored on the 10th, at 11.99 €. */
export const monthly = {
  name: "Spotify",
  category: "music",
  price_cents: 1199,
  interval_count: 1,
  interval_unit: "month",
  anchor_date: "2026-01-10",
} satisfies SubscriptionCreate;

export async function createSubscription(
  api: ApiClient,
  body: SubscriptionCreate,
): Promise<Subscription> {
  const { data, response } = await api.POST("/subscriptions", {
    body: body as CreateBody,
  });
  expect(response.status, "POST /subscriptions").toBe(201);
  return data as Subscription;
}

export async function getSubscription(
  api: ApiClient,
  id: number,
): Promise<Subscription> {
  const { data, response } = await api.GET("/subscriptions/{id}", {
    params: { path: { id } },
  });
  expect(response.status, "GET /subscriptions/{id}").toBe(200);
  return data as Subscription;
}

export async function changeStatus(
  api: ApiClient,
  id: number,
  body: components["schemas"]["SubscriptionStatusChange"],
): Promise<Subscription> {
  const { data, response } = await api.POST("/subscriptions/{id}/status", {
    params: { path: { id } },
    body,
  });
  expect(response.status, "POST /subscriptions/{id}/status").toBe(200);
  return data as Subscription;
}

export async function payments(api: ApiClient, id: number): Promise<Payment[]> {
  const { data, response } = await api.GET("/admin/payments", {
    params: { query: { subscription_id: id } },
  });
  expect(response.status, "GET /admin/payments").toBe(200);
  return data?.items ?? [];
}

/** Each payment as "due date, status, source, expected cents", by due date. */
export async function schedule(api: ApiClient, id: number): Promise<string[]> {
  return (await payments(api, id)).map(
    (payment) =>
      `${payment.due_date} ${payment.status} ${payment.source} ${String(payment.expected_cents)}`,
  );
}
