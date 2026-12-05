package dev.subtrack.api;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import dev.subtrack.persistence.IsoText;
import dev.subtrack.service.SubscriptionChanges;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import java.math.BigInteger;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

// Not a record: Jackson passes absent record components through the null handler, so they look like
// null.
@AtLeastOneField
final class SubscriptionUpdateRequest implements PartialRequest {

  @JsonProperty
  private @Nullable Optional<@Min(1) @Max(Long.MAX_VALUE) BigInteger> catalogServiceId;

  @JsonProperty
  @JsonSetter(nulls = Nulls.FAIL)
  @MinCodePoints(1)
  @MaxCodePoints(200)
  @TrimmedText
  private @Nullable String name;

  @JsonProperty
  @JsonSetter(nulls = Nulls.FAIL)
  @OneOf(CodeSet.CATEGORY)
  private @Nullable String category;

  @JsonProperty
  private @Nullable Optional<@MinCodePoints(1) @MaxCodePoints(200) @TrimmedText String> planName;

  @JsonProperty
  @JsonSetter(nulls = Nulls.FAIL)
  @Min(1) @Max(366) private @Nullable BigInteger intervalCount;

  @JsonProperty
  @JsonSetter(nulls = Nulls.FAIL)
  @OneOf(CodeSet.INTERVAL_UNIT)
  private @Nullable String intervalUnit;

  @JsonProperty
  @JsonSetter(nulls = Nulls.FAIL)
  @ApiDate
  private @Nullable String anchorDate;

  @JsonProperty private @Nullable Optional<@ApiDate String> trialEndDate;

  @JsonProperty
  @JsonSetter(nulls = Nulls.FAIL)
  @ApiDate
  private @Nullable String endsOn;

  @JsonProperty
  private @Nullable Optional<@MinCodePoints(1) @MaxCodePoints(100) @TrimmedText String>
      paymentMethod;

  @JsonProperty
  @JsonSetter(nulls = Nulls.FAIL)
  private @Nullable Boolean autoConfirm;

  @JsonProperty
  @JsonSetter(nulls = Nulls.FAIL)
  private @Nullable Boolean remindersEnabled;

  @JsonProperty private @Nullable Optional<@Min(0) @Max(365) BigInteger> reminderDays;

  @JsonProperty
  private @Nullable Optional<@Pattern(regexp = WebUrls.PATTERN) @MaxCodePoints(2048) String>
      website;

  @JsonProperty
  private @Nullable Optional<@Pattern(regexp = WebUrls.PATTERN) @MaxCodePoints(2048) String>
      cancelUrl;

  @JsonProperty
  private @Nullable Optional<@MinCodePoints(1) @MaxCodePoints(2000) @TrimmedText String> notes;

  @Override
  public boolean isEmpty() {
    return Stream.of(
            catalogServiceId,
            name,
            category,
            planName,
            intervalCount,
            intervalUnit,
            anchorDate,
            trialEndDate,
            endsOn,
            paymentMethod,
            autoConfirm,
            remindersEnabled,
            reminderDays,
            website,
            cancelUrl,
            notes)
        .allMatch(Objects::isNull);
  }

  SubscriptionChanges changes() {
    return new SubscriptionChanges(
        catalogServiceId == null ? null : catalogServiceId.map(BigInteger::longValueExact),
        name,
        category,
        planName,
        intervalCount == null ? null : intervalCount.intValueExact(),
        intervalUnit,
        anchorDate == null ? null : IsoText.parseDate(anchorDate),
        trialEndDate == null ? null : trialEndDate.map(IsoText::parseDate),
        endsOn == null ? null : IsoText.parseDate(endsOn),
        paymentMethod,
        autoConfirm,
        remindersEnabled,
        reminderDays == null ? null : reminderDays.map(BigInteger::intValueExact),
        website,
        cancelUrl,
        notes);
  }
}
