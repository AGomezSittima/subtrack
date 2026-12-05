from collections.abc import Collection, Sequence
from dataclasses import dataclass
from typing import Protocol

from sqlalchemy import func, select
from sqlalchemy.orm import Session

from subtrack.persistence.models import PaymentRow

SETTLED = ("paid", "skipped", "failed")


@dataclass(frozen=True)
class PaymentTotals:
    count: int
    paid_cents: int


NO_PAYMENTS = PaymentTotals(count=0, paid_cents=0)


class PaymentRepository(Protocol):
    def for_subscription(self, subscription_id: int) -> Sequence[PaymentRow]: ...

    def totals(self, subscription_ids: Collection[int]) -> dict[int, PaymentTotals]: ...

    def has_settled(self, subscription_id: int) -> bool: ...

    def add(self, row: PaymentRow) -> PaymentRow: ...

    def delete(self, row: PaymentRow) -> None: ...


class SqlPaymentRepository:
    def __init__(self, session: Session) -> None:
        self._session = session

    def for_subscription(self, subscription_id: int) -> Sequence[PaymentRow]:
        return self._session.scalars(
            select(PaymentRow)
            .where(PaymentRow.subscription_id == subscription_id)
            .order_by(PaymentRow.due_date, PaymentRow.id)
        ).all()

    def totals(self, subscription_ids: Collection[int]) -> dict[int, PaymentTotals]:
        rows = self._session.execute(
            select(
                PaymentRow.subscription_id,
                func.count(PaymentRow.id),
                func.coalesce(func.sum(PaymentRow.paid_cents), 0),
            )
            .where(PaymentRow.subscription_id.in_(subscription_ids))
            .group_by(PaymentRow.subscription_id)
        ).all()
        return {
            subscription_id: PaymentTotals(count=count, paid_cents=paid_cents or 0)
            for subscription_id, count, paid_cents in rows
        }

    def has_settled(self, subscription_id: int) -> bool:
        return (
            self._session.scalars(
                select(PaymentRow.id).where(
                    PaymentRow.subscription_id == subscription_id,
                    PaymentRow.status.in_(SETTLED),
                )
            ).first()
            is not None
        )

    def add(self, row: PaymentRow) -> PaymentRow:
        self._session.add(row)
        self._session.flush()
        return row

    def delete(self, row: PaymentRow) -> None:
        self._session.delete(row)
        self._session.flush()
