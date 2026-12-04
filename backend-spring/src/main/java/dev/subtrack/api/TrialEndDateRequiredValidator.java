package dev.subtrack.api;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import org.jspecify.annotations.Nullable;

public class TrialEndDateRequiredValidator
    implements ConstraintValidator<TrialEndDateRequired, TrialRequest> {

  @Override
  public boolean isValid(@Nullable TrialRequest request, ConstraintValidatorContext context) {
    if (request == null || !request.isTrial() || !(request.trialEndDate() == null)) {
      return true;
    }
    context.disableDefaultConstraintViolation();
    context
        .buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
        .addPropertyNode("trialEndDate")
        .addConstraintViolation();
    return false;
  }
}
