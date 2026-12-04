package dev.subtrack.api;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import dev.subtrack.persistence.IsoText;
import dev.subtrack.service.StatusChange;
import jakarta.validation.constraints.NotNull;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

// Not a record: Jackson passes absent record components through the null handler, so they look like
// null.
final class SubscriptionStatusChangeRequest {

  @JsonProperty
  @JsonSetter(nulls = Nulls.FAIL)
  @NotNull @OneOf(CodeSet.TARGET_SUBSCRIPTION_STATUS)
  private @Nullable String status;

  @JsonProperty
  @JsonSetter(nulls = Nulls.FAIL)
  @ApiDate
  private @Nullable String date;

  @JsonProperty
  @JsonSetter(nulls = Nulls.FAIL)
  @ApiDate
  private @Nullable String endsOn;

  StatusChange change() {
    return new StatusChange(
        Objects.requireNonNull(status),
        date == null ? null : IsoText.parseDate(date),
        endsOn == null ? null : IsoText.parseDate(endsOn));
  }
}
