from dataclasses import dataclass
from datetime import date, datetime

from subtrack.clock.clock import Clock
from subtrack.persistence.models import PriceHistoryRow, SubscriptionRow
from subtrack.repository.transaction import Repositories, Transaction
from subtrack.service.errors import InvalidFieldsError, NotFoundError, PriceChangeExistsError
from subtrack.service.payment_planning import PaymentPlanning


@dataclass(frozen=True)
class PriceEntry:
    id: int
    subscription_id: int
    price_cents: int
    effective_from: date
    created_at: datetime


@dataclass(frozen=True)
class NewPriceChange:
    price_cents: int
    effective_from: date


class PriceService:
    def __init__(self, transaction: Transaction, clock: Clock, planning: PaymentPlanning) -> None:
        self._transaction = transaction
        self._clock = clock
        self._planning = planning

    def history(self, subscription_id: int) -> list[PriceEntry]:
        with self._transaction() as repositories:
            _subscription(repositories, subscription_id)
            rows = repositories.price_history.for_subscription(subscription_id)
            return [_entry(row) for row in rows]

    def add(self, subscription_id: int, change: NewPriceChange) -> PriceEntry:
        now = self._clock.now()
        with self._transaction() as repositories:
            subscription = _subscription(repositories, subscription_id)
            if change.effective_from < subscription.anchor_date:
                raise InvalidFieldsError(["/effective_from"])
            if repositories.price_history.exists(subscription_id, change.effective_from):
                raise PriceChangeExistsError
            row = repositories.price_history.add(
                PriceHistoryRow(
                    subscription_id=subscription_id,
                    price_cents=change.price_cents,
                    effective_from=change.effective_from,
                    created_at=now,
                )
            )
            subscription.updated_at = now
            self._planning.replan(repositories, subscription, now=now)
            return _entry(row)


def _subscription(repositories: Repositories, subscription_id: int) -> SubscriptionRow:
    row = repositories.subscriptions.get(subscription_id)
    if row is None:
        raise NotFoundError
    return row


def _entry(row: PriceHistoryRow) -> PriceEntry:
    return PriceEntry(
        id=row.id,
        subscription_id=row.subscription_id,
        price_cents=row.price_cents,
        effective_from=row.effective_from,
        created_at=row.created_at,
    )
