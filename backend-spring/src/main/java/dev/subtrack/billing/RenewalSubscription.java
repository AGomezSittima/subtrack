package dev.subtrack.billing;

import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

public record RenewalSubscription(
    LocalDate anchorDate,
    Interval interval,
    SubscriptionStatus status,
    boolean archived,
    @Nullable LocalDate endsOn) {

  public RenewalSubscription {
    if (status == SubscriptionStatus.CANCELLED && endsOn == null) {
      throw new BillingInputException(BillingErrorCode.ENDS_ON_REQUIRED);
    }
  }
}
