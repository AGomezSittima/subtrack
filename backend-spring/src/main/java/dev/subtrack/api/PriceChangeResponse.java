package dev.subtrack.api;

import dev.subtrack.service.PriceEntry;
import java.time.Instant;
import java.time.LocalDate;

record PriceChangeResponse(
    long id, long subscriptionId, long priceCents, LocalDate effectiveFrom, Instant createdAt) {

  static PriceChangeResponse of(PriceEntry entry) {
    return new PriceChangeResponse(
        entry.id(),
        entry.subscriptionId(),
        entry.priceCents(),
        entry.effectiveFrom(),
        entry.createdAt());
  }
}
