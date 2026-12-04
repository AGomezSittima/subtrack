import pytest

from subtrack.billing.payments import PriceChange, SubscriptionStatus
from subtrack.billing.renewals import (
    RenewalSubscription,
    current_price,
    default_ends_on,
    next_renewal_date,
)
from tests.support.cases import (
    Json,
    failure_message,
    load_cases,
    parse_date,
    parse_interval,
    parse_optional_date,
)


@pytest.mark.parametrize("case", load_cases("subscription-terms.json"))
def test_subscription_terms(case: Json) -> None:
    given = case["input"]
    today = parse_date(given["today"])
    value = given["subscription"]
    subscription = RenewalSubscription(
        anchor_date=parse_date(value["anchor_date"]),
        interval=parse_interval(value["interval"]),
        status=SubscriptionStatus(value["status"]),
        archived=value["archived"],
        ends_on=parse_optional_date(value.get("ends_on")),
    )
    history = [
        PriceChange(
            price_cents=change["price_cents"], effective_from=parse_date(change["effective_from"])
        )
        for change in given["price_history"]
    ]

    next_renewal = next_renewal_date(today, subscription)
    actual = {
        "price_cents": current_price(history, today),
        "next_renewal_date": None if next_renewal is None else next_renewal.isoformat(),
        "default_ends_on": default_ends_on(
            subscription.anchor_date, subscription.interval, today
        ).isoformat(),
    }
    assert actual == case["expected"], failure_message(case)
