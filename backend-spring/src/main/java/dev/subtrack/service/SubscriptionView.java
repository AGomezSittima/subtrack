package dev.subtrack.service;

import dev.subtrack.billing.Fraction;
import java.time.Instant;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

public record SubscriptionView(
    long id,
    @Nullable Long catalogServiceId,
    String name,
    String category,
    @Nullable String planName,
    long priceCents,
    int intervalCount,
    String intervalUnit,
    LocalDate anchorDate,
    String status,
    @Nullable LocalDate trialEndDate,
    @Nullable LocalDate cancelledAt,
    @Nullable LocalDate pausedAt,
    @Nullable LocalDate resumedOn,
    @Nullable LocalDate endsOn,
    @Nullable String paymentMethod,
    boolean autoConfirm,
    boolean remindersEnabled,
    @Nullable Integer reminderDays,
    @Nullable String website,
    @Nullable String cancelUrl,
    @Nullable String notes,
    @Nullable Instant archivedAt,
    @Nullable LocalDate unarchivedOn,
    @Nullable LocalDate nextRenewalDate,
    Fraction monthlyEquivalent,
    long monthlyEquivalentCents,
    long yearlyEquivalentCents,
    long paymentCount,
    long totalPaidCents,
    Instant createdAt,
    Instant updatedAt) {}
