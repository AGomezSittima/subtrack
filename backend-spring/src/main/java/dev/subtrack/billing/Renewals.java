package dev.subtrack.billing;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import org.jspecify.annotations.Nullable;

public final class Renewals {

  private static final Comparator<PriceChange> BY_EFFECTIVE_FROM =
      Comparator.comparing(PriceChange::effectiveFrom);

  private Renewals() {}

  public static long currentPrice(List<PriceChange> priceHistory, LocalDate today) {
    if (priceHistory.isEmpty()) {
      throw new BillingInputException(BillingErrorCode.PRICE_HISTORY_EMPTY);
    }
    return priceHistory.stream()
        .filter(change -> !change.effectiveFrom().isAfter(today))
        .max(BY_EFFECTIVE_FROM)
        .or(() -> priceHistory.stream().min(BY_EFFECTIVE_FROM))
        .orElseThrow()
        .priceCents();
  }

  public static @Nullable LocalDate nextRenewalDate(
      LocalDate today, RenewalSubscription subscription) {
    if (subscription.archived() || subscription.status() == SubscriptionStatus.PAUSED) {
      return null;
    }
    LocalDate due =
        BillingDates.firstBillingDateOnOrAfter(
            subscription.anchorDate(), subscription.interval(), today);
    LocalDate endsOn = subscription.endsOn();
    if (subscription.status() == SubscriptionStatus.CANCELLED && endsOn != null) {
      return due.isBefore(endsOn) ? due : null;
    }
    return due;
  }

  public static LocalDate defaultEndsOn(
      LocalDate anchor, Interval interval, LocalDate cancelledOn) {
    return BillingDates.firstBillingDateOnOrAfter(anchor, interval, cancelledOn.plusDays(1));
  }
}
