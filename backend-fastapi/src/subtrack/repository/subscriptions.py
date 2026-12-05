from collections.abc import Sequence
from typing import Protocol

from sqlalchemy import select
from sqlalchemy.orm import Session

from subtrack.persistence.models import SubscriptionRow


class SubscriptionRepository(Protocol):
    def search(
        self, *, status: str | None, category: str | None, archived: bool
    ) -> Sequence[SubscriptionRow]: ...

    def get(self, subscription_id: int) -> SubscriptionRow | None: ...

    def add(self, row: SubscriptionRow) -> SubscriptionRow: ...

    def delete(self, row: SubscriptionRow) -> None: ...


class SqlSubscriptionRepository:
    def __init__(self, session: Session) -> None:
        self._session = session

    def search(
        self, *, status: str | None, category: str | None, archived: bool
    ) -> Sequence[SubscriptionRow]:
        statement = select(SubscriptionRow).where(
            SubscriptionRow.archived_at.is_not(None)
            if archived
            else SubscriptionRow.archived_at.is_(None)
        )
        if status is not None:
            statement = statement.where(SubscriptionRow.status == status)
        if category is not None:
            statement = statement.where(SubscriptionRow.category == category)
        statement = statement.order_by(SubscriptionRow.name.collate("NOCASE"), SubscriptionRow.id)
        return self._session.scalars(statement).all()

    def get(self, subscription_id: int) -> SubscriptionRow | None:
        return self._session.get(SubscriptionRow, subscription_id)

    def add(self, row: SubscriptionRow) -> SubscriptionRow:
        self._session.add(row)
        self._session.flush()
        return row

    def delete(self, row: SubscriptionRow) -> None:
        self._session.delete(row)
        self._session.flush()
