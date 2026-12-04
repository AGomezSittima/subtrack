package dev.subtrack.api;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import dev.subtrack.persistence.IsoText;
import dev.subtrack.service.NewSubscription;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.math.BigInteger;
import java.util.Objects;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

// Not a record: Jackson passes absent record components through the null handler, so they look like
// null.
@TrialEndDateRequired
@TrialEndDateNotNull
final class SubscriptionCreateRequest implements TrialRequest {

  @JsonProperty
  @Min(1) @Max(Long.MAX_VALUE) private @Nullable BigInteger catalogServiceId;

  @JsonProperty
  @JsonSetter(nulls = Nulls.FAIL)
  @NotNull @MinCodePoints(1)
  @MaxCodePoints(200)
  @TrimmedText
  private @Nullable String name;

  @JsonProperty
  @JsonSetter(nulls = Nulls.FAIL)
  @NotNull @OneOf(CodeSet.CATEGORY)
  private @Nullable String category;

  @JsonProperty
  @MinCodePoints(1)
  @MaxCodePoints(200)
  @TrimmedText
  private @Nullable String planName;

  @JsonProperty
  @JsonSetter(nulls = Nulls.FAIL)
  @NotNull @Min(0) @Max(InputCents.MAX) private @Nullable BigInteger priceCents;

  @JsonProperty
  @JsonSetter(nulls = Nulls.FAIL)
  @NotNull @Min(1) @Max(366) private @Nullable BigInteger intervalCount;

  @JsonProperty
  @JsonSetter(nulls = Nulls.FAIL)
  @NotNull @OneOf(CodeSet.INTERVAL_UNIT)
  private @Nullable String intervalUnit;

  @JsonProperty
  @JsonSetter(nulls = Nulls.FAIL)
  @NotNull @ApiDate
  private @Nullable String anchorDate;

  @JsonProperty
  @JsonSetter(nulls = Nulls.FAIL)
  @OneOf(CodeSet.NEW_SUBSCRIPTION_STATUS)
  private @Nullable String status;

  @JsonProperty private @Nullable Optional<@ApiDate String> trialEndDate;

  @JsonProperty
  @MinCodePoints(1)
  @MaxCodePoints(100)
  @TrimmedText
  private @Nullable String paymentMethod;

  @JsonProperty
  @JsonSetter(nulls = Nulls.FAIL)
  private @Nullable Boolean autoConfirm;

  @JsonProperty
  @JsonSetter(nulls = Nulls.FAIL)
  private @Nullable Boolean remindersEnabled;

  @JsonProperty
  @Min(0) @Max(365) private @Nullable BigInteger reminderDays;

  @JsonProperty
  @Pattern(regexp = WebUrls.PATTERN) @MaxCodePoints(2048)
  private @Nullable String website;

  @JsonProperty
  @Pattern(regexp = WebUrls.PATTERN) @MaxCodePoints(2048)
  private @Nullable String cancelUrl;

  @JsonProperty
  @MinCodePoints(1)
  @MaxCodePoints(2000)
  @TrimmedText
  private @Nullable String notes;

  @JsonProperty
  @JsonSetter(nulls = Nulls.FAIL)
  private @Nullable Boolean backfill;

  @Override
  public boolean isTrial() {
    return "trial".equals(status);
  }

  @Override
  public @Nullable Optional<String> trialEndDate() {
    return trialEndDate;
  }

  NewSubscription subscription() {
    return new NewSubscription(
        catalogServiceId == null ? null : catalogServiceId.longValueExact(),
        Objects.requireNonNull(name),
        Objects.requireNonNull(category),
        planName,
        Objects.requireNonNull(priceCents).longValueExact(),
        Objects.requireNonNull(intervalCount).intValueExact(),
        Objects.requireNonNull(intervalUnit),
        IsoText.parseDate(Objects.requireNonNull(anchorDate)),
        status == null ? "active" : status,
        trialEndDate == null ? null : trialEndDate.map(IsoText::parseDate).orElse(null),
        paymentMethod,
        Boolean.TRUE.equals(autoConfirm),
        !Boolean.FALSE.equals(remindersEnabled),
        reminderDays == null ? null : reminderDays.intValueExact(),
        website,
        cancelUrl,
        notes,
        Boolean.TRUE.equals(backfill));
  }
}
