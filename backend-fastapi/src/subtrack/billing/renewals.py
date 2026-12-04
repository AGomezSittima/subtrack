from collections.abc import Sequence
from dataclasses import dataclass
from datetime import date, timedelta

from subtrack.billing.dates import first_billing_date_on_or_after
from subtrack.billing.errors import BillingErrorCode, BillingInputError
from subtrack.billing.interval import Interval
from subtrack.billing.payments import PriceChange, SubscriptionStatus


@dataclass(frozen=True, slots=True, kw_only=True)
class RenewalSubscription:
    anchor_date: date
    interval: Interval
    status: SubscriptionStatus
    archived: bool
    ends_on: date | None = None

    def __post_init__(self) -> None:
        if self.status is SubscriptionStatus.CANCELLED and self.ends_on is None:
            raise BillingInputError(BillingErrorCode.ENDS_ON_REQUIRED)


def current_price(price_history: Sequence[PriceChange], today: date) -> int:
    if not price_history:
        raise BillingInputError(BillingErrorCode.PRICE_HISTORY_EMPTY)
    in_force = [change for change in price_history if change.effective_from <= today]
    if not in_force:
        return min(price_history, key=lambda change: change.effective_from).price_cents
    return max(in_force, key=lambda change: change.effective_from).price_cents


def next_renewal_date(today: date, subscription: RenewalSubscription) -> date | None:
    if subscription.archived or subscription.status is SubscriptionStatus.PAUSED:
        return None
    due = first_billing_date_on_or_after(subscription.anchor_date, subscription.interval, today)
    ends_on = subscription.ends_on
    if subscription.status is SubscriptionStatus.CANCELLED and ends_on is not None:
        return due if due < ends_on else None
    return due


def default_ends_on(anchor: date, interval: Interval, cancelled_on: date) -> date:
    return first_billing_date_on_or_after(anchor, interval, cancelled_on + timedelta(days=1))
