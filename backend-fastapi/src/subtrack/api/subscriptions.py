from typing import Annotated, Literal, Self, get_args

from fastapi import APIRouter, Depends, Path, Query, Response, status
from pydantic import (
    MISSING,
    BaseModel,
    ConfigDict,
    Field,
    ValidationInfo,
    field_validator,
    model_validator,
)
from pydantic_core import PydanticCustomError

from subtrack.api.dependencies import subscription_service
from subtrack.api.parameters import QueryParameters, path_id
from subtrack.api.types import (
    ApiDate,
    ApiTimestamp,
    Category,
    Id,
    InputCents,
    IntervalCount,
    IntervalUnit,
    Note,
    PaymentMethodLabel,
    PlanName,
    ReminderDays,
    ServiceName,
    SubscriptionStatus,
    WebUrl,
)
from subtrack.service.subscription_views import SubscriptionView
from subtrack.service.subscriptions import (
    NewSubscription,
    StatusChange,
    SubscriptionChanges,
    SubscriptionFilter,
    SubscriptionService,
    SubscriptionSort,
)
from subtrack.service.unset import UNSET

_REQUEST = ConfigDict(extra="forbid", strict=True, frozen=True)
_RESPONSE = ConfigDict(extra="forbid", frozen=True)

_STATUSES = get_args(SubscriptionStatus.__value__)
_CATEGORIES = get_args(Category.__value__)


class SubscriptionCreate(BaseModel):
    model_config = _REQUEST

    catalog_service_id: Id | None = None
    name: ServiceName
    category: Category
    plan_name: PlanName | None = None
    price_cents: InputCents
    interval_count: IntervalCount
    interval_unit: IntervalUnit
    anchor_date: ApiDate
    status: Literal["trial", "active"] = "active"
    trial_end_date: ApiDate | MISSING | None = Field(default=MISSING, validate_default=True)
    payment_method: PaymentMethodLabel | None = None
    auto_confirm: bool = False
    reminders_enabled: bool = True
    reminder_days: ReminderDays | None = None
    website: WebUrl | None = None
    cancel_url: WebUrl | None = None
    notes: Note | None = None
    backfill: bool = False

    @field_validator("trial_end_date", mode="after")
    @classmethod
    def _trial_has_end_date(cls, value: object, info: ValidationInfo) -> object:
        if info.data.get("status") != "trial":
            return value
        if value is MISSING:
            raise PydanticCustomError("missing", "Field required")
        if value is None:
            raise PydanticCustomError("date_type", "Input should be a valid date")
        return value


class SubscriptionUpdate(BaseModel):
    model_config = _REQUEST

    catalog_service_id: Id | MISSING | None = MISSING
    name: ServiceName | MISSING = MISSING
    category: Category | MISSING = MISSING
    plan_name: PlanName | MISSING | None = MISSING
    interval_count: IntervalCount | MISSING = MISSING
    interval_unit: IntervalUnit | MISSING = MISSING
    anchor_date: ApiDate | MISSING = MISSING
    trial_end_date: ApiDate | MISSING | None = MISSING
    ends_on: ApiDate | MISSING = MISSING
    payment_method: PaymentMethodLabel | MISSING | None = MISSING
    auto_confirm: bool | MISSING = MISSING
    reminders_enabled: bool | MISSING = MISSING
    reminder_days: ReminderDays | MISSING | None = MISSING
    website: WebUrl | MISSING | None = MISSING
    cancel_url: WebUrl | MISSING | None = MISSING
    notes: Note | MISSING | None = MISSING

    @model_validator(mode="after")
    def _at_least_one_field(self) -> Self:
        if not self.model_fields_set:
            raise PydanticCustomError("missing", "At least one field is required")
        return self


class SubscriptionStatusChange(BaseModel):
    model_config = _REQUEST

    status: Literal["active", "paused", "cancelled"]
    date: ApiDate | MISSING = MISSING
    ends_on: ApiDate | MISSING = MISSING


class SubscriptionResponse(BaseModel):
    model_config = _RESPONSE

    id: int
    catalog_service_id: int | None
    name: str
    category: str
    plan_name: str | None
    price_cents: int
    interval_count: int
    interval_unit: str
    anchor_date: ApiDate
    status: str
    trial_end_date: ApiDate | None
    cancelled_at: ApiDate | None
    paused_at: ApiDate | None
    resumed_on: ApiDate | None
    ends_on: ApiDate | None
    payment_method: str | None
    auto_confirm: bool
    reminders_enabled: bool
    reminder_days: int | None
    website: str | None
    cancel_url: str | None
    notes: str | None
    archived_at: ApiTimestamp | None
    unarchived_on: ApiDate | None
    next_renewal_date: ApiDate | None
    monthly_equivalent_cents: int
    yearly_equivalent_cents: int
    payment_count: int
    total_paid_cents: int
    created_at: ApiTimestamp
    updated_at: ApiTimestamp


class SubscriptionList(BaseModel):
    model_config = _RESPONSE

    items: list[SubscriptionResponse]


router = APIRouter(prefix="/subscriptions", tags=["subscriptions"])

type Subscriptions = Annotated[SubscriptionService, Depends(subscription_service)]
type IdParameter = Annotated[str, Path(alias="id")]


@router.api_route("", methods=["GET", "HEAD"])
def list_subscriptions(
    subscriptions: Subscriptions,
    status_: Annotated[str | None, Query(alias="status")] = None,
    category: Annotated[str | None, Query()] = None,
    archived: Annotated[str | None, Query()] = None,
    sort: Annotated[str | None, Query()] = None,
) -> SubscriptionList:
    parameters = QueryParameters()
    criteria = SubscriptionFilter(
        status=parameters.choice("status", status_, _STATUSES),
        category=parameters.choice("category", category, _CATEGORIES),
        archived=parameters.boolean("archived", archived, default=False),
        sort=SubscriptionSort(
            parameters.choice("sort", sort, tuple(SubscriptionSort))
            or SubscriptionSort.NEXT_RENEWAL
        ),
    )
    parameters.check()
    return SubscriptionList(items=[_response(view) for view in subscriptions.search(criteria)])


@router.post("", status_code=status.HTTP_201_CREATED)
def create_subscription(
    body: SubscriptionCreate, subscriptions: Subscriptions
) -> SubscriptionResponse:
    view = subscriptions.create(
        NewSubscription(
            catalog_service_id=body.catalog_service_id,
            name=body.name,
            category=body.category,
            plan_name=body.plan_name,
            price_cents=body.price_cents,
            interval_count=body.interval_count,
            interval_unit=body.interval_unit,
            anchor_date=body.anchor_date,
            status=body.status,
            trial_end_date=None if body.trial_end_date is MISSING else body.trial_end_date,
            payment_method=body.payment_method,
            auto_confirm=body.auto_confirm,
            reminders_enabled=body.reminders_enabled,
            reminder_days=body.reminder_days,
            website=body.website,
            cancel_url=body.cancel_url,
            notes=body.notes,
            backfill=body.backfill,
        )
    )
    return _response(view)


@router.api_route("/{id}", methods=["GET", "HEAD"])
def get_subscription(
    subscription_id: IdParameter, subscriptions: Subscriptions
) -> SubscriptionResponse:
    return _response(subscriptions.get(path_id(subscription_id)))


@router.patch("/{id}")
def update_subscription(
    subscription_id: IdParameter, body: SubscriptionUpdate, subscriptions: Subscriptions
) -> SubscriptionResponse:
    changes = SubscriptionChanges(
        **{
            field: UNSET if (value := getattr(body, field)) is MISSING else value
            for field in SubscriptionUpdate.model_fields
        }
    )
    return _response(subscriptions.update(path_id(subscription_id), changes))


@router.delete("/{id}", status_code=status.HTTP_204_NO_CONTENT, response_class=Response)
def delete_subscription(subscription_id: IdParameter, subscriptions: Subscriptions) -> Response:
    subscriptions.delete(path_id(subscription_id))
    return Response(status_code=status.HTTP_204_NO_CONTENT)


@router.post("/{id}/status")
def change_subscription_status(
    subscription_id: IdParameter, body: SubscriptionStatusChange, subscriptions: Subscriptions
) -> SubscriptionResponse:
    change = StatusChange(
        status=body.status,
        on=None if body.date is MISSING else body.date,
        ends_on=None if body.ends_on is MISSING else body.ends_on,
    )
    return _response(subscriptions.change_status(path_id(subscription_id), change))


@router.post("/{id}/archive")
def archive_subscription(
    subscription_id: IdParameter, subscriptions: Subscriptions
) -> SubscriptionResponse:
    return _response(subscriptions.archive(path_id(subscription_id)))


@router.post("/{id}/unarchive")
def unarchive_subscription(
    subscription_id: IdParameter, subscriptions: Subscriptions
) -> SubscriptionResponse:
    return _response(subscriptions.unarchive(path_id(subscription_id)))


def _response(view: SubscriptionView) -> SubscriptionResponse:
    return SubscriptionResponse(
        id=view.id,
        catalog_service_id=view.catalog_service_id,
        name=view.name,
        category=view.category,
        plan_name=view.plan_name,
        price_cents=view.price_cents,
        interval_count=view.interval_count,
        interval_unit=view.interval_unit,
        anchor_date=view.anchor_date,
        status=view.status,
        trial_end_date=view.trial_end_date,
        cancelled_at=view.cancelled_at,
        paused_at=view.paused_at,
        resumed_on=view.resumed_on,
        ends_on=view.ends_on,
        payment_method=view.payment_method,
        auto_confirm=view.auto_confirm,
        reminders_enabled=view.reminders_enabled,
        reminder_days=view.reminder_days,
        website=view.website,
        cancel_url=view.cancel_url,
        notes=view.notes,
        archived_at=view.archived_at,
        unarchived_on=view.unarchived_on,
        next_renewal_date=view.next_renewal_date,
        monthly_equivalent_cents=view.monthly_equivalent_cents,
        yearly_equivalent_cents=view.yearly_equivalent_cents,
        payment_count=view.payment_count,
        total_paid_cents=view.total_paid_cents,
        created_at=view.created_at,
        updated_at=view.updated_at,
    )
