package dev.subtrack.service;

import dev.subtrack.billing.Interval;
import dev.subtrack.billing.IntervalUnit;
import dev.subtrack.billing.Payment;
import dev.subtrack.billing.PaymentPlan;
import dev.subtrack.billing.PaymentPlanner;
import dev.subtrack.billing.PaymentSettings;
import dev.subtrack.billing.PaymentSource;
import dev.subtrack.billing.PaymentStatus;
import dev.subtrack.billing.PaymentSubscription;
import dev.subtrack.billing.PriceChange;
import dev.subtrack.billing.Renewals;
import dev.subtrack.billing.SubscriptionStatus;
import dev.subtrack.clock.HomeZone;
import dev.subtrack.persistence.PaymentEntity;
import dev.subtrack.persistence.PriceChangeEntity;
import dev.subtrack.persistence.SubscriptionEntity;
import dev.subtrack.repository.PaymentRepository;
import dev.subtrack.repository.PriceHistoryRepository;
import dev.subtrack.repository.SettingKey;
import dev.subtrack.repository.SettingRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
public class PaymentPlanning {

  private final HomeZone homeZone;
  private final SettingRepository settings;
  private final PriceHistoryRepository priceHistory;
  private final PaymentRepository payments;

  public PaymentPlanning(
      HomeZone homeZone,
      SettingRepository settings,
      PriceHistoryRepository priceHistory,
      PaymentRepository payments) {
    this.homeZone = homeZone;
    this.settings = settings;
    this.priceHistory = priceHistory;
    this.payments = payments;
  }

  static List<PriceChange> priceChanges(List<PriceChangeEntity> rows) {
    return rows.stream()
        .map(row -> new PriceChange(row.getPriceCents(), row.getEffectiveFrom()))
        .toList();
  }

  static Interval intervalOf(SubscriptionEntity subscription) {
    return new Interval(
        subscription.getIntervalCount(),
        Codes.parse(IntervalUnit.class, subscription.getIntervalUnit()));
  }

  @Transactional(propagation = Propagation.MANDATORY)
  public void replan(SubscriptionEntity subscription, Instant now, boolean backfill) {
    LocalDate today = homeZone.dateOf(now);
    int horizon =
        Integer.parseInt(Objects.requireNonNull(settings.value(SettingKey.PAYMENT_HORIZON_DAYS)));
    List<PriceChange> history =
        priceChanges(priceHistory.findBySubscriptionIdOrderByEffectiveFrom(subscription.getId()));
    List<PaymentEntity> rows =
        payments.findBySubscriptionIdOrderByDueDateAscIdAsc(subscription.getId());

    PaymentPlan plan =
        PaymentPlanner.planPayments(
            today,
            new PaymentSettings(horizon),
            planned(subscription),
            history,
            rows.stream().map(PaymentPlanning::payment).toList(),
            backfill);

    Map<Long, PaymentEntity> byId =
        rows.stream().collect(Collectors.toMap(PaymentEntity::getId, Function.identity()));
    plan.deletedIds().stream().sorted().forEach(id -> payments.delete(byId.get(id)));
    for (Payment payment : plan.payments()) {
      Long id = payment.id();
      if (id == null) {
        payments.save(newRow(subscription.getId(), payment, now));
      } else if (plan.updatedIds().contains(id)) {
        update(Objects.requireNonNull(byId.get(id)), payment, now);
      }
    }

    long price = Renewals.currentPrice(history, today);
    String status = Codes.of(plan.status());
    if (!status.equals(subscription.getStatus()) || price != subscription.getPriceCents()) {
      subscription.setStatus(status);
      subscription.setPriceCents(price);
      subscription.setUpdatedAt(now);
    }
  }

  private PaymentSubscription planned(SubscriptionEntity subscription) {
    Instant archivedAt = subscription.getArchivedAt();
    return new PaymentSubscription(
        subscription.getAnchorDate(),
        intervalOf(subscription),
        Codes.parse(SubscriptionStatus.class, subscription.getStatus()),
        homeZone.dateOf(subscription.getCreatedAt()),
        subscription.isAutoConfirm(),
        subscription.getTrialEndDate(),
        subscription.getPausedAt(),
        subscription.getResumedOn(),
        subscription.getEndsOn(),
        archivedAt == null ? null : homeZone.dateOf(archivedAt),
        subscription.getUnarchivedOn());
  }

  private static Payment payment(PaymentEntity row) {
    return new Payment(
        row.getId(),
        row.getDueDate(),
        row.getExpectedCents(),
        Codes.parse(PaymentStatus.class, row.getStatus()),
        Codes.parse(PaymentSource.class, row.getSource()),
        row.getPaidCents(),
        row.getPaidDate());
  }

  private static PaymentEntity newRow(long subscriptionId, Payment payment, Instant now) {
    PaymentEntity row = new PaymentEntity();
    row.setSubscriptionId(subscriptionId);
    row.setDueDate(payment.dueDate());
    row.setSource(Codes.of(payment.source()));
    row.setCreatedAt(now);
    update(row, payment, now);
    return row;
  }

  private static void update(PaymentEntity row, Payment payment, Instant now) {
    row.setExpectedCents(payment.expectedCents());
    row.setPaidCents(payment.paidCents());
    row.setPaidDate(payment.paidDate());
    row.setStatus(Codes.of(payment.status()));
    row.setUpdatedAt(now);
  }
}
