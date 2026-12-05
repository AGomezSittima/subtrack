package dev.subtrack.api;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import dev.subtrack.persistence.IsoText;
import dev.subtrack.service.NewPriceChange;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.math.BigInteger;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

// Not a record: Jackson passes absent record components through the null handler, so they look like
// null.
final class PriceChangeCreateRequest {

  @JsonProperty
  @JsonSetter(nulls = Nulls.FAIL)
  @NotNull @Min(0) @Max(InputCents.MAX) private @Nullable BigInteger priceCents;

  @JsonProperty
  @JsonSetter(nulls = Nulls.FAIL)
  @NotNull @ApiDate
  private @Nullable String effectiveFrom;

  NewPriceChange change() {
    return new NewPriceChange(
        Objects.requireNonNull(priceCents).longValueExact(),
        IsoText.parseDate(Objects.requireNonNull(effectiveFrom)));
  }
}
