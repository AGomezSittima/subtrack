package dev.subtrack.service;

import java.time.LocalDate;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

public record SubscriptionChanges(
    @Nullable Optional<Long> catalogServiceId,
    @Nullable String name,
    @Nullable String category,
    @Nullable Optional<String> planName,
    @Nullable Integer intervalCount,
    @Nullable String intervalUnit,
    @Nullable LocalDate anchorDate,
    @Nullable Optional<LocalDate> trialEndDate,
    @Nullable LocalDate endsOn,
    @Nullable Optional<String> paymentMethod,
    @Nullable Boolean autoConfirm,
    @Nullable Boolean remindersEnabled,
    @Nullable Optional<Integer> reminderDays,
    @Nullable Optional<String> website,
    @Nullable Optional<String> cancelUrl,
    @Nullable Optional<String> notes) {}
