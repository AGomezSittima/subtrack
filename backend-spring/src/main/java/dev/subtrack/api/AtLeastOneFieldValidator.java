package dev.subtrack.api;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import org.jspecify.annotations.Nullable;

public class AtLeastOneFieldValidator
    implements ConstraintValidator<AtLeastOneField, PartialRequest> {

  @Override
  public boolean isValid(@Nullable PartialRequest request, ConstraintValidatorContext context) {
    return request == null || !request.isEmpty();
  }
}
