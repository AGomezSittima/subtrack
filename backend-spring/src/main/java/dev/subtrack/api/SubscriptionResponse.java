package dev.subtrack.api;

import dev.subtrack.service.SubscriptionView;
import java.time.Instant;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

record SubscriptionResponse(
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
    long monthlyEquivalentCents,
    long yearlyEquivalentCents,
    long paymentCount,
    long totalPaidCents,
    Instant createdAt,
    Instant updatedAt) {

  static SubscriptionResponse of(SubscriptionView view) {
    return new SubscriptionResponse(
        view.id(),
        view.catalogServiceId(),
        view.name(),
        view.category(),
        view.planName(),
        view.priceCents(),
        view.intervalCount(),
        view.intervalUnit(),
        view.anchorDate(),
        view.status(),
        view.trialEndDate(),
        view.cancelledAt(),
        view.pausedAt(),
        view.resumedOn(),
        view.endsOn(),
        view.paymentMethod(),
        view.autoConfirm(),
        view.remindersEnabled(),
        view.reminderDays(),
        view.website(),
        view.cancelUrl(),
        view.notes(),
        view.archivedAt(),
        view.unarchivedOn(),
        view.nextRenewalDate(),
        view.monthlyEquivalentCents(),
        view.yearlyEquivalentCents(),
        view.paymentCount(),
        view.totalPaidCents(),
        view.createdAt(),
        view.updatedAt());
  }
}
