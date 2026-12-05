from collections.abc import Iterator
from datetime import date, timedelta

from dateutil.relativedelta import relativedelta

from subtrack.billing.errors import BillingErrorCode, BillingInputError
from subtrack.billing.interval import MONTHS_IN_A_YEAR, Interval, IntervalUnit

DAYS_IN_A_WEEK = 7


def billing_date(anchor: date, interval: Interval, n: int) -> date:
    if n < 0:
        raise BillingInputError(BillingErrorCode.NEGATIVE_INDEX)
    steps = n * interval.count
    match interval.unit:
        case IntervalUnit.DAY:
            return anchor + timedelta(days=steps)
        case IntervalUnit.WEEK:
            return anchor + timedelta(weeks=steps)
        case IntervalUnit.MONTH:
            return anchor + relativedelta(months=steps)
        case IntervalUnit.YEAR:
            return anchor + relativedelta(months=steps * MONTHS_IN_A_YEAR)


def billing_dates(anchor: date, interval: Interval, count: int) -> list[date]:
    return [billing_date(anchor, interval, n) for n in range(1, count + 1)]


def billing_dates_between(
    anchor: date, interval: Interval, start: date, end: date
) -> Iterator[date]:
    n = _first_index_on_or_after(anchor, interval, start)
    while (due := billing_date(anchor, interval, n)) <= end:
        yield due
        n += 1


def first_billing_date_on_or_after(anchor: date, interval: Interval, day: date) -> date:
    return billing_date(anchor, interval, _first_index_on_or_after(anchor, interval, day))


def is_billing_date(anchor: date, interval: Interval, day: date) -> bool:
    return first_billing_date_on_or_after(anchor, interval, day) == day


def _first_index_on_or_after(anchor: date, interval: Interval, day: date) -> int:
    match interval.unit:
        case IntervalUnit.DAY | IntervalUnit.WEEK:
            span = interval.count * (DAYS_IN_A_WEEK if interval.unit is IntervalUnit.WEEK else 1)
            n = -((anchor - day).days // span)
        case IntervalUnit.MONTH | IntervalUnit.YEAR:
            span = interval.count * (MONTHS_IN_A_YEAR if interval.unit is IntervalUnit.YEAR else 1)
            months = (day.year - anchor.year) * MONTHS_IN_A_YEAR + day.month - anchor.month
            n = -(-months // span)
    n = max(n, 0)
    while billing_date(anchor, interval, n) < day:
        n += 1
    return n
