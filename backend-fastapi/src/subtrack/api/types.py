from datetime import date, datetime
from typing import Annotated, Literal

from pydantic import Field, PlainSerializer, PlainValidator
from pydantic_core import PydanticCustomError

from subtrack.api.parameters import INT64_MAX
from subtrack.persistence.isotext import format_date, format_timestamp, parse_date, parse_timestamp

FORMAT_ERROR = "subtrack_format"
TRIMMED = r"^[^ \t\n\r](?:[\s\S]*[^ \t\n\r])?$"
# JSON Schema's \S (ECMA-262): neither Python's nor the Rust regex engine's matches the same set.
ECMA_WHITE_SPACE = "\t\n\v\f\r \u00a0\u1680\u2000-\u200a\u2028\u2029\u202f\u205f\u3000\ufeff"
WEB_URL = f"^https?://[^{ECMA_WHITE_SPACE}]+$"


def _timestamp(value: object) -> datetime:
    if isinstance(value, datetime) and value.tzinfo is not None:
        return value
    if not isinstance(value, str):
        raise PydanticCustomError("string_type", "Input should be a valid string")
    try:
        return parse_timestamp(value)
    except ValueError:
        raise PydanticCustomError(
            FORMAT_ERROR, "Input should be a UTC timestamp like 2026-11-10T15:18:00.000Z"
        ) from None


def _date(value: object) -> date:
    if isinstance(value, date) and not isinstance(value, datetime):
        return value
    if not isinstance(value, str):
        raise PydanticCustomError("string_type", "Input should be a valid string")
    try:
        return parse_date(value)
    except ValueError:
        raise PydanticCustomError(FORMAT_ERROR, "Input should be a date like 2026-12-01") from None


type TrimmedText = Annotated[str, Field(min_length=1, pattern=TRIMMED)]
type ServiceName = Annotated[TrimmedText, Field(max_length=200)]
type PlanName = Annotated[TrimmedText, Field(max_length=200)]
type PaymentMethodLabel = Annotated[TrimmedText, Field(max_length=100)]
type Note = Annotated[TrimmedText, Field(max_length=2000)]
type WebUrl = Annotated[str, Field(max_length=2048, pattern=WEB_URL)]
type Category = Literal[
    "music",
    "video",
    "vpn",
    "cloud",
    "ai",
    "software",
    "domains",
    "gaming",
    "news",
    "education",
    "other",
]
type IntervalUnit = Literal["day", "week", "month", "year"]
type SubscriptionStatus = Literal["trial", "active", "paused", "cancelled"]
type Id = Annotated[int, Field(ge=1, le=INT64_MAX)]
type InputCents = Annotated[int, Field(ge=0, le=100_000_000)]
type IntervalCount = Annotated[int, Field(ge=1, le=366)]
type ReminderDays = Annotated[int, Field(ge=0, le=365)]

ApiDate = Annotated[
    date,
    PlainValidator(_date),
    PlainSerializer(format_date, return_type=str),
]

ApiTimestamp = Annotated[
    datetime,
    PlainValidator(_timestamp),
    PlainSerializer(format_timestamp, return_type=str),
]
