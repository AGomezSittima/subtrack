package dev.subtrack.service;

import java.time.Instant;
import java.time.LocalDate;

public record PriceEntry(
    long id, long subscriptionId, long priceCents, LocalDate effectiveFrom, Instant createdAt) {}
