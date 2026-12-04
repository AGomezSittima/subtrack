package dev.subtrack.service;

import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

public record NewSubscription(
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
    @Nullable String paymentMethod,
    boolean autoConfirm,
    boolean remindersEnabled,
    @Nullable Integer reminderDays,
    @Nullable String website,
    @Nullable String cancelUrl,
    @Nullable String notes,
    boolean backfill) {}
