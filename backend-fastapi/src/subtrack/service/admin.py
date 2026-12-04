from datetime import datetime

from subtrack.clock.home_zone import HomeZone
from subtrack.clock.settable import SettableClock
from subtrack.repository.template import TemplateRepository
from subtrack.repository.transaction import Transaction
from subtrack.service.payment_views import PaymentView, payment_view


class AdminService:
    def __init__(
        self,
        template: TemplateRepository,
        clock: SettableClock,
        home_zone: HomeZone,
        transaction: Transaction,
    ) -> None:
        self._template = template
        self._clock = clock
        self._home_zone = home_zone
        self._transaction = transaction

    def reset(self) -> None:
        self._template.restore()
        self._clock.unpin()
        self._home_zone.reload()

    def set_clock(self, now: datetime) -> None:
        self._clock.pin(now)

    def payments(self, subscription_id: int) -> list[PaymentView]:
        with self._transaction() as repositories:
            subscription = repositories.subscriptions.get(subscription_id)
            if subscription is None:
                return []
            rows = repositories.payments.for_subscription(subscription_id)
            return [payment_view(row, subscription.name) for row in rows]
