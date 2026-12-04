package dev.subtrack.billing;

import static dev.subtrack.billing.support.Cases.JSON;
import static dev.subtrack.billing.support.Cases.date;
import static dev.subtrack.billing.support.Cases.enumValue;
import static dev.subtrack.billing.support.Cases.failureMessage;
import static dev.subtrack.billing.support.Cases.interval;
import static dev.subtrack.billing.support.Cases.isoDate;
import static dev.subtrack.billing.support.Cases.normalized;
import static dev.subtrack.billing.support.Cases.optionalDate;
import static org.assertj.core.api.Assertions.assertThat;

import dev.subtrack.billing.support.Cases;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

class SubscriptionTermsCasesTest {

  static Stream<Arguments> cases() {
    return Cases.load("subscription-terms.json");
  }

  @ParameterizedTest
  @MethodSource("cases")
  void subscriptionTerms(JsonNode testCase) {
    JsonNode given = testCase.get("input");
    LocalDate today = date(given.get("today"));
    JsonNode value = given.get("subscription");
    RenewalSubscription subscription =
        new RenewalSubscription(
            date(value.get("anchor_date")),
            interval(value.get("interval")),
            enumValue(SubscriptionStatus.class, value.get("status")),
            value.get("archived").asBoolean(),
            optionalDate(value, "ends_on"));
    List<PriceChange> history =
        given
            .get("price_history")
            .valueStream()
            .map(change ->
                new PriceChange(
                    change.get("price_cents").asLong(), date(change.get("effective_from"))))
            .toList();

    ObjectNode actual = JSON.createObjectNode();
    actual.put("price_cents", Renewals.currentPrice(history, today));
    actual.put("next_renewal_date", isoDate(Renewals.nextRenewalDate(today, subscription)));
    actual.put(
        "default_ends_on",
        Renewals.defaultEndsOn(subscription.anchorDate(), subscription.interval(), today)
            .toString());
    assertThat(normalized(actual)).as(failureMessage(testCase)).isEqualTo(testCase.get("expected"));
  }
}
