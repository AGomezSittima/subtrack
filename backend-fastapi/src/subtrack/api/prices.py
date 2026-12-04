from typing import Annotated

from fastapi import APIRouter, Depends, Path, status
from pydantic import BaseModel, ConfigDict

from subtrack.api.dependencies import price_service
from subtrack.api.parameters import path_id
from subtrack.api.types import ApiDate, ApiTimestamp, InputCents
from subtrack.service.prices import NewPriceChange, PriceEntry, PriceService


class PriceChangeCreate(BaseModel):
    model_config = ConfigDict(extra="forbid", strict=True, frozen=True)

    price_cents: InputCents
    effective_from: ApiDate


class PriceChangeResponse(BaseModel):
    model_config = ConfigDict(extra="forbid", frozen=True)

    id: int
    subscription_id: int
    price_cents: int
    effective_from: ApiDate
    created_at: ApiTimestamp


class PriceChangeList(BaseModel):
    model_config = ConfigDict(extra="forbid", frozen=True)

    items: list[PriceChangeResponse]


router = APIRouter(prefix="/subscriptions/{id}/prices", tags=["prices"])

type Prices = Annotated[PriceService, Depends(price_service)]
type IdParameter = Annotated[str, Path(alias="id")]


@router.api_route("", methods=["GET", "HEAD"])
def list_price_changes(subscription_id: IdParameter, prices: Prices) -> PriceChangeList:
    entries = prices.history(path_id(subscription_id))
    return PriceChangeList(items=[_response(entry) for entry in entries])


@router.post("", status_code=status.HTTP_201_CREATED)
def create_price_change(
    subscription_id: IdParameter, body: PriceChangeCreate, prices: Prices
) -> PriceChangeResponse:
    entry = prices.add(
        path_id(subscription_id),
        NewPriceChange(price_cents=body.price_cents, effective_from=body.effective_from),
    )
    return _response(entry)


def _response(entry: PriceEntry) -> PriceChangeResponse:
    return PriceChangeResponse(
        id=entry.id,
        subscription_id=entry.subscription_id,
        price_cents=entry.price_cents,
        effective_from=entry.effective_from,
        created_at=entry.created_at,
    )
