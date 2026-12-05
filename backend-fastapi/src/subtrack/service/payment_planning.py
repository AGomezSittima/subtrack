from collections.abc import Sequence
from datetime import datetime

from subtrack.billing.interval import Interval, IntervalUnit
from subtrack.billing.payments import (
    Payment,
    PaymentSettings,
    PaymentSource,
    PaymentStatus,
    PaymentSubscription,
    PriceChange,
    SubscriptionStatus,
    plan_payments,
)
from subtrack.billing.renewals import current_price
from subtrack.clock.home_zone import HomeZone
from subtrack.persistence.models import PaymentRow, PriceHistoryRow, SubscriptionRow
from subtrack.repository.setting_key import SettingKey
from subtrack.repository.transaction import Repositories


def price_changes(rows: Sequence[PriceHistoryRow]) -> list[PriceChange]:
    return [
        PriceChange(price_cents=row.price_cents, effective_from=row.effective_from) for row in rows
    ]


def interval_of(row: SubscriptionRow) -> Interval:
    return Interval(count=row.interval_count, unit=IntervalUnit(row.interval_unit))


class PaymentPlanning:
    def __init__(self, home_zone: HomeZone) -> None:
        self._home_zone = home_zone

    def replan(
        self,
        repositories: Repositories,
        subscription: SubscriptionRow,
        *,
        now: datetime,
        backfill: bool = False,
    ) -> None:
        today = self._home_zone.date_of(now)
        horizon = repositories.settings.value(SettingKey.PAYMENT_HORIZON_DAYS)
        if horizon is None:
            msg = "payment_horizon_days is not set"
            raise LookupError(msg)
        history = price_changes(repositories.price_history.for_subscription(subscription.id))
        rows = repositories.payments.for_subscription(subscription.id)

        plan = plan_payments(
            today,
            PaymentSettings(payment_horizon_days=int(horizon)),
            self._planned(subscription),
            history,
            [_payment(row) for row in rows],
            backfill=backfill,
        )

        by_id = {row.id: row for row in rows}
        for payment_id in sorted(plan.deleted_ids):
            repositories.payments.delete(by_id[payment_id])
        for payment in plan.payments:
            if payment.id is None:
                repositories.payments.add(_new_row(subscription.id, payment, now))
            elif payment.id in plan.updated_ids:
                _update_row(by_id[payment.id], payment, now)

        price = current_price(history, today)
        if plan.status.value != subscription.status or price != subscription.price_cents:
            subscription.status = plan.status.value
            subscription.price_cents = price
            subscription.updated_at = now

    def _planned(self, row: SubscriptionRow) -> PaymentSubscription:
        return PaymentSubscription(
            anchor_date=row.anchor_date,
            interval=interval_of(row),
            status=SubscriptionStatus(row.status),
            created_on=self._home_zone.date_of(row.created_at),
            auto_confirm=row.auto_confirm,
            trial_end_date=row.trial_end_date,
            paused_at=row.paused_at,
            resumed_on=row.resumed_on,
            ends_on=row.ends_on,
            archived_on=None
            if row.archived_at is None
            else self._home_zone.date_of(row.archived_at),
            unarchived_on=row.unarchived_on,
        )


def _payment(row: PaymentRow) -> Payment:
    return Payment(
        id=row.id,
        due_date=row.due_date,
        expected_cents=row.expected_cents,
        status=PaymentStatus(row.status),
        source=PaymentSource(row.source),
        paid_cents=row.paid_cents,
        paid_date=row.paid_date,
    )


def _new_row(subscription_id: int, payment: Payment, now: datetime) -> PaymentRow:
    return PaymentRow(
        subscription_id=subscription_id,
        due_date=payment.due_date,
        expected_cents=payment.expected_cents,
        paid_cents=payment.paid_cents,
        paid_date=payment.paid_date,
        status=payment.status.value,
        source=payment.source.value,
        note=None,
        created_at=now,
        updated_at=now,
    )


def _update_row(row: PaymentRow, payment: Payment, now: datetime) -> None:
    row.expected_cents = payment.expected_cents
    row.paid_cents = payment.paid_cents
    row.paid_date = payment.paid_date
    row.status = payment.status.value
    row.updated_at = now
