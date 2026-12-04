from collections.abc import Callable, Iterator
from contextlib import AbstractContextManager, contextmanager
from dataclasses import dataclass

from sqlalchemy.orm import Session, sessionmaker

from subtrack.repository.catalog import CatalogRepository, SqlCatalogRepository
from subtrack.repository.payments import PaymentRepository, SqlPaymentRepository
from subtrack.repository.price_history import PriceHistoryRepository, SqlPriceHistoryRepository
from subtrack.repository.sessions import SessionRepository, SqlSessionRepository
from subtrack.repository.settings import SettingRepository, SqlSettingRepository
from subtrack.repository.subscriptions import SqlSubscriptionRepository, SubscriptionRepository


@dataclass(frozen=True)
class Repositories:
    settings: SettingRepository
    sessions: SessionRepository
    catalog: CatalogRepository
    subscriptions: SubscriptionRepository
    price_history: PriceHistoryRepository
    payments: PaymentRepository


type Transaction = Callable[[], AbstractContextManager[Repositories]]


def sql_transaction(session_factory: sessionmaker[Session]) -> Transaction:

    @contextmanager
    def transaction() -> Iterator[Repositories]:
        with session_factory.begin() as session:
            yield Repositories(
                settings=SqlSettingRepository(session),
                sessions=SqlSessionRepository(session),
                catalog=SqlCatalogRepository(session),
                subscriptions=SqlSubscriptionRepository(session),
                price_history=SqlPriceHistoryRepository(session),
                payments=SqlPaymentRepository(session),
            )

    return transaction
