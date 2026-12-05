from datetime import date, datetime

from sqlalchemy import Boolean, Integer, Text
from sqlalchemy.orm import DeclarativeBase, Mapped, mapped_column

from subtrack.persistence.types import CatalogPlans, IsoDate, StoredPlan, UtcTimestamp


class Base(DeclarativeBase):
    pass


class SettingRow(Base):
    __tablename__ = "setting"

    id: Mapped[int] = mapped_column(primary_key=True)
    key: Mapped[str] = mapped_column(Text, unique=True)
    value: Mapped[str | None] = mapped_column(Text)
    updated_at: Mapped[datetime] = mapped_column(UtcTimestamp)


class SessionRow(Base):
    __tablename__ = "session"

    id: Mapped[int] = mapped_column(primary_key=True)
    token_hash: Mapped[str] = mapped_column(Text, unique=True)
    created_at: Mapped[datetime] = mapped_column(UtcTimestamp)
    last_activity_at: Mapped[datetime] = mapped_column(UtcTimestamp)


class CatalogServiceRow(Base):
    __tablename__ = "catalog_service"

    id: Mapped[int] = mapped_column(primary_key=True)
    builtin_key: Mapped[str | None] = mapped_column(Text, unique=True)
    name: Mapped[str] = mapped_column(Text)
    domain: Mapped[str | None] = mapped_column(Text)
    category: Mapped[str] = mapped_column(Text)
    default_plans: Mapped[list[StoredPlan]] = mapped_column(CatalogPlans)
    hidden: Mapped[bool] = mapped_column(Boolean)
    created_at: Mapped[datetime] = mapped_column(UtcTimestamp)
    updated_at: Mapped[datetime] = mapped_column(UtcTimestamp)


class SubscriptionRow(Base):
    __tablename__ = "subscription"

    id: Mapped[int] = mapped_column(primary_key=True)
    catalog_service_id: Mapped[int | None] = mapped_column(Integer)
    name: Mapped[str] = mapped_column(Text)
    category: Mapped[str] = mapped_column(Text)
    plan_name: Mapped[str | None] = mapped_column(Text)
    price_cents: Mapped[int] = mapped_column(Integer)
    interval_count: Mapped[int] = mapped_column(Integer)
    interval_unit: Mapped[str] = mapped_column(Text)
    anchor_date: Mapped[date] = mapped_column(IsoDate)
    status: Mapped[str] = mapped_column(Text)
    trial_end_date: Mapped[date | None] = mapped_column(IsoDate)
    cancelled_at: Mapped[date | None] = mapped_column(IsoDate)
    paused_at: Mapped[date | None] = mapped_column(IsoDate)
    resumed_on: Mapped[date | None] = mapped_column(IsoDate)
    ends_on: Mapped[date | None] = mapped_column(IsoDate)
    payment_method: Mapped[str | None] = mapped_column(Text)
    auto_confirm: Mapped[bool] = mapped_column(Boolean)
    reminders_enabled: Mapped[bool] = mapped_column(Boolean)
    reminder_days: Mapped[int | None] = mapped_column(Integer)
    website: Mapped[str | None] = mapped_column(Text)
    cancel_url: Mapped[str | None] = mapped_column(Text)
    notes: Mapped[str | None] = mapped_column(Text)
    archived_at: Mapped[datetime | None] = mapped_column(UtcTimestamp)
    unarchived_on: Mapped[date | None] = mapped_column(IsoDate)
    created_at: Mapped[datetime] = mapped_column(UtcTimestamp)
    updated_at: Mapped[datetime] = mapped_column(UtcTimestamp)


class PriceHistoryRow(Base):
    __tablename__ = "price_history"

    id: Mapped[int] = mapped_column(primary_key=True)
    subscription_id: Mapped[int] = mapped_column(Integer)
    price_cents: Mapped[int] = mapped_column(Integer)
    effective_from: Mapped[date] = mapped_column(IsoDate)
    created_at: Mapped[datetime] = mapped_column(UtcTimestamp)


class PaymentRow(Base):
    __tablename__ = "payment"

    id: Mapped[int] = mapped_column(primary_key=True)
    subscription_id: Mapped[int] = mapped_column(Integer)
    due_date: Mapped[date] = mapped_column(IsoDate)
    expected_cents: Mapped[int] = mapped_column(Integer)
    paid_cents: Mapped[int | None] = mapped_column(Integer)
    paid_date: Mapped[date | None] = mapped_column(IsoDate)
    status: Mapped[str] = mapped_column(Text)
    source: Mapped[str] = mapped_column(Text)
    note: Mapped[str | None] = mapped_column(Text)
    created_at: Mapped[datetime] = mapped_column(UtcTimestamp)
    updated_at: Mapped[datetime] = mapped_column(UtcTimestamp)
