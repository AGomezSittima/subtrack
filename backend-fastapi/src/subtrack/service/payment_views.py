from dataclasses import dataclass
from datetime import date, datetime

from subtrack.persistence.models import PaymentRow


@dataclass(frozen=True)
class PaymentView:
    id: int
    subscription_id: int
    subscription_name: str
    due_date: date
    expected_cents: int
    paid_cents: int | None
    paid_date: date | None
    status: str
    source: str
    note: str | None
    created_at: datetime
    updated_at: datetime


def payment_view(row: PaymentRow, subscription_name: str) -> PaymentView:
    return PaymentView(
        id=row.id,
        subscription_id=row.subscription_id,
        subscription_name=subscription_name,
        due_date=row.due_date,
        expected_cents=row.expected_cents,
        paid_cents=row.paid_cents,
        paid_date=row.paid_date,
        status=row.status,
        source=row.source,
        note=row.note,
        created_at=row.created_at,
        updated_at=row.updated_at,
    )
