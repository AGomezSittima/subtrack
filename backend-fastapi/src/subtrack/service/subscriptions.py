from collections.abc import Sequence
from dataclasses import dataclass
from datetime import date
from enum import StrEnum

from subtrack.billing.payments import can_backfill
from subtrack.billing.renewals import default_ends_on
from subtrack.clock.clock import Clock
from subtrack.clock.home_zone import HomeZone
from subtrack.persistence.models import PriceHistoryRow, SubscriptionRow
from subtrack.repository.payments import NO_PAYMENTS
from subtrack.repository.transaction import Repositories, Transaction
from subtrack.service.errors import (
    InvalidFieldsError,
    InvalidStatusTransitionError,
    NotFoundError,
)
from subtrack.service.payment_planning import PaymentPlanning, interval_of, price_changes
from subtrack.service.subscription_views import SubscriptionView, subscription_view
from subtrack.service.unset import UNSET, Unset

_TRANSITIONS = {
    "trial": {"active", "paused", "cancelled"},
    "active": {"paused", "cancelled"},
    "paused": {"active", "cancelled"},
    "cancelled": {"active"},
}


class SubscriptionSort(StrEnum):
    NEXT_RENEWAL = "next_renewal"
    COST = "cost"
    NAME = "name"


@dataclass(frozen=True)
class SubscriptionFilter:
    status: str | None
    category: str | None
    archived: bool
    sort: SubscriptionSort


@dataclass(frozen=True, kw_only=True)
class NewSubscription:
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
    payment_method: str | None
    auto_confirm: bool
    reminders_enabled: bool
    reminder_days: int | None
    website: str | None
    cancel_url: str | None
    notes: str | None
    backfill: bool


@dataclass(frozen=True, kw_only=True)
class SubscriptionChanges:
    catalog_service_id: int | Unset | None = UNSET
    name: str | Unset = UNSET
    category: str | Unset = UNSET
    plan_name: str | Unset | None = UNSET
    interval_count: int | Unset = UNSET
    interval_unit: str | Unset = UNSET
    anchor_date: date | Unset = UNSET
    trial_end_date: date | Unset | None = UNSET
    ends_on: date | Unset = UNSET
    payment_method: str | Unset | None = UNSET
    auto_confirm: bool | Unset = UNSET
    reminders_enabled: bool | Unset = UNSET
    reminder_days: int | Unset | None = UNSET
    website: str | Unset | None = UNSET
    cancel_url: str | Unset | None = UNSET
    notes: str | Unset | None = UNSET


@dataclass(frozen=True)
class StatusChange:
    status: str
    on: date | None
    ends_on: date | None


class SubscriptionService:
    def __init__(
        self,
        transaction: Transaction,
        clock: Clock,
        home_zone: HomeZone,
        planning: PaymentPlanning,
    ) -> None:
        self._transaction = transaction
        self._clock = clock
        self._home_zone = home_zone
        self._planning = planning

    def search(self, criteria: SubscriptionFilter) -> list[SubscriptionView]:
        today = self._home_zone.today()
        with self._transaction() as repositories:
            rows = repositories.subscriptions.search(
                status=criteria.status, category=criteria.category, archived=criteria.archived
            )
            ids = [row.id for row in rows]
            history = repositories.price_history.for_subscriptions(ids)
            totals = repositories.payments.totals(ids)
            views = [
                subscription_view(
                    row,
                    price_changes(history[row.id]),
                    totals.get(row.id, NO_PAYMENTS),
                    today,
                )
                for row in rows
            ]
        return _sorted(views, criteria.sort)

    def get(self, subscription_id: int) -> SubscriptionView:
        today = self._home_zone.today()
        with self._transaction() as repositories:
            return _view(repositories, _row(repositories, subscription_id), today)

    def create(self, new: NewSubscription) -> SubscriptionView:
        now = self._clock.now()
        today = self._home_zone.date_of(now)
        with self._transaction() as repositories:
            invalid: list[str] = []
            if new.catalog_service_id is not None and (
                repositories.catalog.get(new.catalog_service_id) is None
            ):
                invalid.append("/catalog_service_id")
            if new.backfill and not can_backfill(new.anchor_date, today):
                invalid.append("/backfill")
            _check(invalid)
            row = repositories.subscriptions.add(
                SubscriptionRow(
                    catalog_service_id=new.catalog_service_id,
                    name=new.name,
                    category=new.category,
                    plan_name=new.plan_name,
                    price_cents=new.price_cents,
                    interval_count=new.interval_count,
                    interval_unit=new.interval_unit,
                    anchor_date=new.anchor_date,
                    status=new.status,
                    trial_end_date=new.trial_end_date,
                    cancelled_at=None,
                    paused_at=None,
                    resumed_on=None,
                    ends_on=None,
                    payment_method=new.payment_method,
                    auto_confirm=new.auto_confirm,
                    reminders_enabled=new.reminders_enabled,
                    reminder_days=new.reminder_days,
                    website=new.website,
                    cancel_url=new.cancel_url,
                    notes=new.notes,
                    archived_at=None,
                    unarchived_on=None,
                    created_at=now,
                    updated_at=now,
                )
            )
            repositories.price_history.add(
                PriceHistoryRow(
                    subscription_id=row.id,
                    price_cents=new.price_cents,
                    effective_from=new.anchor_date,
                    created_at=now,
                )
            )
            self._planning.replan(repositories, row, now=now, backfill=new.backfill)
            return _view(repositories, row, today)

    def update(self, subscription_id: int, changes: SubscriptionChanges) -> SubscriptionView:
        now = self._clock.now()
        today = self._home_zone.date_of(now)
        with self._transaction() as repositories:
            row = _row(repositories, subscription_id)
            _check(_invalid_changes(repositories, row, changes))
            _apply(row, changes)
            row.updated_at = now
            self._planning.replan(repositories, row, now=now)
            return _view(repositories, row, today)

    def delete(self, subscription_id: int) -> None:
        with self._transaction() as repositories:
            repositories.subscriptions.delete(_row(repositories, subscription_id))

    def change_status(self, subscription_id: int, change: StatusChange) -> SubscriptionView:
        now = self._clock.now()
        today = self._home_zone.date_of(now)
        with self._transaction() as repositories:
            row = _row(repositories, subscription_id)
            on = today if change.on is None else change.on
            invalid: list[str] = []
            if change.on is not None and (change.status == "active" or change.on > today):
                invalid.append("/date")
            if change.ends_on is not None and (change.status != "cancelled" or change.ends_on < on):
                invalid.append("/ends_on")
            _check(invalid)
            if change.status not in _TRANSITIONS[row.status]:
                raise InvalidStatusTransitionError
            match change.status:
                case "paused":
                    row.paused_at = on
                case "cancelled":
                    row.cancelled_at = on
                    row.ends_on = (
                        default_ends_on(row.anchor_date, interval_of(row), on)
                        if change.ends_on is None
                        else change.ends_on
                    )
                    row.paused_at = None
                case _:
                    if row.status in {"paused", "cancelled"}:
                        row.resumed_on = today
                    row.paused_at = None
                    row.cancelled_at = None
                    row.ends_on = None
            row.status = change.status
            row.updated_at = now
            self._planning.replan(repositories, row, now=now)
            return _view(repositories, row, today)

    def archive(self, subscription_id: int) -> SubscriptionView:
        now = self._clock.now()
        today = self._home_zone.date_of(now)
        with self._transaction() as repositories:
            row = _row(repositories, subscription_id)
            if row.archived_at is None:
                row.archived_at = now
                row.updated_at = now
                self._planning.replan(repositories, row, now=now)
            return _view(repositories, row, today)

    def unarchive(self, subscription_id: int) -> SubscriptionView:
        now = self._clock.now()
        today = self._home_zone.date_of(now)
        with self._transaction() as repositories:
            row = _row(repositories, subscription_id)
            if row.archived_at is not None:
                row.archived_at = None
                row.unarchived_on = today
                row.updated_at = now
                self._planning.replan(repositories, row, now=now)
            return _view(repositories, row, today)


def _row(repositories: Repositories, subscription_id: int) -> SubscriptionRow:
    row = repositories.subscriptions.get(subscription_id)
    if row is None:
        raise NotFoundError
    return row


def _view(repositories: Repositories, row: SubscriptionRow, today: date) -> SubscriptionView:
    history = price_changes(repositories.price_history.for_subscription(row.id))
    totals = repositories.payments.totals([row.id]).get(row.id, NO_PAYMENTS)
    return subscription_view(row, history, totals, today)


def _invalid_changes(
    repositories: Repositories, row: SubscriptionRow, changes: SubscriptionChanges
) -> list[str]:
    invalid: list[str] = []
    service_id = changes.catalog_service_id
    if (
        isinstance(service_id, int)
        and service_id != row.catalog_service_id
        and repositories.catalog.get(service_id) is None
    ):
        invalid.append("/catalog_service_id")
    rescheduled = [
        pointer
        for pointer, value, current in (
            ("/anchor_date", changes.anchor_date, row.anchor_date),
            ("/interval_count", changes.interval_count, row.interval_count),
            ("/interval_unit", changes.interval_unit, row.interval_unit),
        )
        if value is not UNSET and value != current
    ]
    if rescheduled and repositories.payments.has_settled(row.id):
        invalid += rescheduled
    if isinstance(changes.anchor_date, date):
        history = repositories.price_history.for_subscription(row.id)
        if changes.anchor_date < min(entry.effective_from for entry in history):
            invalid.append("/anchor_date")
    if isinstance(changes.ends_on, date) and (
        row.status != "cancelled"
        or (row.cancelled_at is not None and changes.ends_on < row.cancelled_at)
    ):
        invalid.append("/ends_on")
    if changes.trial_end_date is None and row.status == "trial":
        invalid.append("/trial_end_date")
    return invalid


def _apply(row: SubscriptionRow, changes: SubscriptionChanges) -> None:
    for field in (
        "catalog_service_id",
        "name",
        "category",
        "plan_name",
        "interval_count",
        "interval_unit",
        "anchor_date",
        "trial_end_date",
        "ends_on",
        "payment_method",
        "auto_confirm",
        "reminders_enabled",
        "reminder_days",
        "website",
        "cancel_url",
        "notes",
    ):
        value = getattr(changes, field)
        if value is not UNSET:
            setattr(row, field, value)


def _check(pointers: Sequence[str]) -> None:
    if pointers:
        raise InvalidFieldsError(pointers)


def _sorted(views: list[SubscriptionView], sort: SubscriptionSort) -> list[SubscriptionView]:
    match sort:
        case SubscriptionSort.NAME:
            return views
        case SubscriptionSort.COST:
            return sorted(views, key=lambda view: (-view.monthly_equivalent, view.id))
        case SubscriptionSort.NEXT_RENEWAL:
            return sorted(views, key=_renewal_order)


def _renewal_order(view: SubscriptionView) -> tuple[bool, date, int]:
    renewal = view.next_renewal_date
    return (renewal is None, renewal or date.min, view.id)
