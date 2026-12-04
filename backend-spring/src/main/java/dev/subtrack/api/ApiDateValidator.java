package dev.subtrack.api;

import dev.subtrack.persistence.IsoText;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import org.jspecify.annotations.Nullable;

public class ApiDateValidator implements ConstraintValidator<ApiDate, String> {

  @Override
  public boolean isValid(@Nullable String value, ConstraintValidatorContext context) {
    if (value == null) {
      return true;
    }
    try {
      IsoText.parseDate(value);
      return true;
    } catch (IllegalArgumentException e) {
      return false;
    }
  }
}
