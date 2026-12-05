from typing import Annotated

from fastapi import APIRouter, Depends, Query, Response, status
from pydantic import BaseModel, ConfigDict

from subtrack.api.dependencies import admin_service
from subtrack.api.parameters import QueryParameters
from subtrack.api.types import ApiDate, ApiTimestamp
from subtrack.service.admin import AdminService
from subtrack.service.payment_views import PaymentView


class ClockSetRequest(BaseModel):
    model_config = ConfigDict(extra="forbid", strict=True, frozen=True)

    now: ApiTimestamp


class PaymentResponse(BaseModel):
    model_config = ConfigDict(extra="forbid", frozen=True)

    id: int
    subscription_id: int
    subscription_name: str
    due_date: ApiDate
    expected_cents: int
    paid_cents: int | None
    paid_date: ApiDate | None
    status: str
    source: str
    note: str | None
    created_at: ApiTimestamp
    updated_at: ApiTimestamp


class PaymentList(BaseModel):
    model_config = ConfigDict(extra="forbid", frozen=True)

    items: list[PaymentResponse]


router = APIRouter(prefix="/admin", tags=["admin"])


@router.post("/clock", status_code=status.HTTP_204_NO_CONTENT, response_class=Response)
def set_clock(
    body: ClockSetRequest, admin: Annotated[AdminService, Depends(admin_service)]
) -> Response:
    admin.set_clock(body.now)
    return Response(status_code=status.HTTP_204_NO_CONTENT)


@router.post("/reset", status_code=status.HTTP_204_NO_CONTENT, response_class=Response)
def reset(admin: Annotated[AdminService, Depends(admin_service)]) -> Response:
    admin.reset()
    return Response(status_code=status.HTTP_204_NO_CONTENT)


@router.api_route("/payments", methods=["GET", "HEAD"])
def list_payments_for_test(
    admin: Annotated[AdminService, Depends(admin_service)],
    subscription_id: Annotated[str | None, Query()] = None,
) -> PaymentList:
    parameters = QueryParameters()
    subscription = parameters.identifier("subscription_id", subscription_id, required=True)
    parameters.check()
    payments = [] if subscription is None else admin.payments(subscription)
    return PaymentList(items=[_payment(payment) for payment in payments])


def _payment(view: PaymentView) -> PaymentResponse:
    return PaymentResponse(
        id=view.id,
        subscription_id=view.subscription_id,
        subscription_name=view.subscription_name,
        due_date=view.due_date,
        expected_cents=view.expected_cents,
        paid_cents=view.paid_cents,
        paid_date=view.paid_date,
        status=view.status,
        source=view.source,
        note=view.note,
        created_at=view.created_at,
        updated_at=view.updated_at,
    )
