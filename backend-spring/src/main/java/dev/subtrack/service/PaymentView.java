package dev.subtrack.service;

import dev.subtrack.persistence.PaymentEntity;
import java.time.Instant;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

public record PaymentView(
    long id,
    long subscriptionId,
    String subscriptionName,
    LocalDate dueDate,
    long expectedCents,
    @Nullable Long paidCents,
    @Nullable LocalDate paidDate,
    String status,
    String source,
    @Nullable String note,
    Instant createdAt,
    Instant updatedAt) {

  static PaymentView of(PaymentEntity row, String subscriptionName) {
    return new PaymentView(
        row.getId(),
        row.getSubscriptionId(),
        subscriptionName,
        row.getDueDate(),
        row.getExpectedCents(),
        row.getPaidCents(),
        row.getPaidDate(),
        row.getStatus(),
        row.getSource(),
        row.getNote(),
        row.getCreatedAt(),
        row.getUpdatedAt());
  }
}
