package dev.subtrack.service;

import dev.subtrack.billing.Costs;
import dev.subtrack.billing.Fraction;
import dev.subtrack.billing.Interval;
import dev.subtrack.billing.PriceChange;
import dev.subtrack.billing.RenewalSubscription;
import dev.subtrack.billing.Renewals;
import dev.subtrack.billing.SubscriptionStatus;
import dev.subtrack.persistence.SubscriptionEntity;
import dev.subtrack.repository.PaymentTotals;
import java.time.LocalDate;
import java.util.List;

final class SubscriptionViews {

  private SubscriptionViews() {}

  static SubscriptionView of(
      SubscriptionEntity row, List<PriceChange> history, PaymentTotals totals, LocalDate today) {
    Interval interval = PaymentPlanning.intervalOf(row);
    long price = Renewals.currentPrice(history, today);
    Fraction monthly = Costs.monthlyEquivalent(price, interval);
    return new SubscriptionView(
        row.getId(),
        row.getCatalogServiceId(),
        row.getName(),
        row.getCategory(),
        row.getPlanName(),
        price,
        row.getIntervalCount(),
        row.getIntervalUnit(),
        row.getAnchorDate(),
        row.getStatus(),
        row.getTrialEndDate(),
        row.getCancelledAt(),
        row.getPausedAt(),
        row.getResumedOn(),
        row.getEndsOn(),
        row.getPaymentMethod(),
        row.isAutoConfirm(),
        row.isRemindersEnabled(),
        row.getReminderDays(),
        row.getWebsite(),
        row.getCancelUrl(),
        row.getNotes(),
        row.getArchivedAt(),
        row.getUnarchivedOn(),
        Renewals.nextRenewalDate(
            today,
            new RenewalSubscription(
                row.getAnchorDate(),
                interval,
                Codes.parse(SubscriptionStatus.class, row.getStatus()),
                row.getArchivedAt() != null,
                row.getEndsOn())),
        monthly,
        Costs.roundHalfUp(monthly),
        Costs.roundHalfUp(Costs.yearlyEquivalent(price, interval)),
        totals.count(),
        totals.paidCents(),
        row.getCreatedAt(),
        row.getUpdatedAt());
  }
}
