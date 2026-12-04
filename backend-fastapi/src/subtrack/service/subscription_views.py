from collections.abc import Sequence
from dataclasses import dataclass
from datetime import date, datetime
from fractions import Fraction

from subtrack.billing.costs import monthly_equivalent, round_half_up, yearly_equivalent
from subtrack.billing.payments import PriceChange, SubscriptionStatus
from subtrack.billing.renewals import RenewalSubscription, current_price, next_renewal_date
from subtrack.persistence.models import SubscriptionRow
from subtrack.repository.payments import PaymentTotals
from subtrack.service.payment_planning import interval_of


@dataclass(frozen=True)
class SubscriptionView:
    id: int
    catalog_service_id: int | None
    name: str
    category: str
    plan_name: str | None
    price_cents: int
    interval_count: int
    interval_unit: str
    anchor_date: date
    status: str
    trial_end_date: date | None
    cancelled_at: date | None
    paused_at: date | None
    resumed_on: date | None
    ends_on: date | None
    payment_method: str | None
    auto_confirm: bool
    reminders_enabled: bool
    reminder_days: int | None
    website: str | None
    cancel_url: str | None
    notes: str | None
    archived_at: datetime | None
    unarchived_on: date | None
    next_renewal_date: date | None
    monthly_equivalent: Fraction
    monthly_equivalent_cents: int
    yearly_equivalent_cents: int
    payment_count: int
    total_paid_cents: int
    created_at: datetime
    updated_at: datetime


def subscription_view(
    row: SubscriptionRow,
    history: Sequence[PriceChange],
    totals: PaymentTotals,
    today: date,
) -> SubscriptionView:
    interval = interval_of(row)
    price = current_price(history, today)
    monthly = monthly_equivalent(price, interval)
    return SubscriptionView(
        id=row.id,
        catalog_service_id=row.catalog_service_id,
        name=row.name,
        category=row.category,
        plan_name=row.plan_name,
        price_cents=price,
        interval_count=row.interval_count,
        interval_unit=row.interval_unit,
        anchor_date=row.anchor_date,
        status=row.status,
        trial_end_date=row.trial_end_date,
        cancelled_at=row.cancelled_at,
        paused_at=row.paused_at,
        resumed_on=row.resumed_on,
        ends_on=row.ends_on,
        payment_method=row.payment_method,
        auto_confirm=row.auto_confirm,
        reminders_enabled=row.reminders_enabled,
        reminder_days=row.reminder_days,
        website=row.website,
        cancel_url=row.cancel_url,
        notes=row.notes,
        archived_at=row.archived_at,
        unarchived_on=row.unarchived_on,
        next_renewal_date=next_renewal_date(
            today,
            RenewalSubscription(
                anchor_date=row.anchor_date,
                interval=interval,
                status=SubscriptionStatus(row.status),
                archived=row.archived_at is not None,
                ends_on=row.ends_on,
            ),
        ),
        monthly_equivalent=monthly,
        monthly_equivalent_cents=round_half_up(monthly),
        yearly_equivalent_cents=round_half_up(yearly_equivalent(price, interval)),
        payment_count=totals.count,
        total_paid_cents=totals.paid_cents,
        created_at=row.created_at,
        updated_at=row.updated_at,
    )
