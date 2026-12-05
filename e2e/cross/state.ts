import { readFileSync, writeFileSync } from "node:fs";
import type { components } from "@subtrack/contract";

import type { ApiClient } from "../support/api";
import { env } from "../support/env";
import { payments } from "../support/subscriptions";

type SubscriptionList = components["schemas"]["SubscriptionList"];

/** Both backends read at the same instant, so the computed fields compare. */
export const READ_AT = Temporal.Instant.from("2026-12-28T12:00:00.000Z");

export interface SubscriptionData {
  active: SubscriptionList;
  byCost: SubscriptionList;
  archived: SubscriptionList;
  prices: components["schemas"]["PriceChangeList"][];
  payments: components["schemas"]["Payment"][][];
}

export interface CrossState {
  writer: components["schemas"]["Health"]["backend"];
  catalog: components["schemas"]["CatalogServiceList"];
  visible: components["schemas"]["CatalogServiceList"];
  subscriptions: SubscriptionData;
}

export async function readSubscriptions(
  api: ApiClient,
): Promise<SubscriptionData> {
  const { data: active } = await api.GET("/subscriptions");
  const { data: byCost } = await api.GET("/subscriptions", {
    params: { query: { sort: "cost" } },
  });
  const { data: archived } = await api.GET("/subscriptions", {
    params: { query: { archived: true } },
  });
  const ids = [...present(active).items, ...present(archived).items]
    .map((item) => item.id)
    .sort((a, b) => a - b);
  const prices = [];
  const paid = [];
  for (const id of ids) {
    const { data } = await api.GET("/subscriptions/{id}/prices", {
      params: { path: { id } },
    });
    prices.push(present(data));
    paid.push(await payments(api, id));
  }
  return {
    active: present(active),
    byCost: present(byCost),
    archived: present(archived),
    prices,
    payments: paid,
  };
}

export function saveState(state: CrossState): void {
  writeFileSync(env.crossState, JSON.stringify(state));
}

export function loadState(): CrossState {
  return JSON.parse(readFileSync(env.crossState, "utf8")) as CrossState;
}

export function present<T>(value: T | undefined): T {
  if (value === undefined) {
    throw new Error("the response had no body");
  }
  return value;
}
