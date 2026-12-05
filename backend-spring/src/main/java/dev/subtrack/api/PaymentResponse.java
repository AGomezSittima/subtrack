package dev.subtrack.api;

import dev.subtrack.service.PaymentView;
import java.time.Instant;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

record PaymentResponse(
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

  static PaymentResponse of(PaymentView view) {
    return new PaymentResponse(
        view.id(),
        view.subscriptionId(),
        view.subscriptionName(),
        view.dueDate(),
        view.expectedCents(),
        view.paidCents(),
        view.paidDate(),
        view.status(),
        view.source(),
        view.note(),
        view.createdAt(),
        view.updatedAt());
  }
}
