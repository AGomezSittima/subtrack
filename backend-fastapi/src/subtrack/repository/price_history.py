from collections import defaultdict
from collections.abc import Collection, Sequence
from datetime import date
from typing import Protocol

from sqlalchemy import select
from sqlalchemy.orm import Session

from subtrack.persistence.models import PriceHistoryRow


class PriceHistoryRepository(Protocol):
    def for_subscription(self, subscription_id: int) -> Sequence[PriceHistoryRow]: ...

    def for_subscriptions(
        self, subscription_ids: Collection[int]
    ) -> dict[int, list[PriceHistoryRow]]: ...

    def exists(self, subscription_id: int, effective_from: date) -> bool: ...

    def add(self, row: PriceHistoryRow) -> PriceHistoryRow: ...


class SqlPriceHistoryRepository:
    def __init__(self, session: Session) -> None:
        self._session = session

    def for_subscription(self, subscription_id: int) -> Sequence[PriceHistoryRow]:
        return self._session.scalars(
            select(PriceHistoryRow)
            .where(PriceHistoryRow.subscription_id == subscription_id)
            .order_by(PriceHistoryRow.effective_from)
        ).all()

    def for_subscriptions(
        self, subscription_ids: Collection[int]
    ) -> dict[int, list[PriceHistoryRow]]:
        rows = self._session.scalars(
            select(PriceHistoryRow)
            .where(PriceHistoryRow.subscription_id.in_(subscription_ids))
            .order_by(PriceHistoryRow.effective_from)
        ).all()
        history: dict[int, list[PriceHistoryRow]] = defaultdict(list)
        for row in rows:
            history[row.subscription_id].append(row)
        return history

    def exists(self, subscription_id: int, effective_from: date) -> bool:
        return (
            self._session.scalars(
                select(PriceHistoryRow.id).where(
                    PriceHistoryRow.subscription_id == subscription_id,
                    PriceHistoryRow.effective_from == effective_from,
                )
            ).first()
            is not None
        )

    def add(self, row: PriceHistoryRow) -> PriceHistoryRow:
        self._session.add(row)
        self._session.flush()
        return row
