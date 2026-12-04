package dev.subtrack.api;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target({ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = TrialEndDateNotNullValidator.class)
public @interface TrialEndDateNotNull {

  String message() default "a trial's trial_end_date can't be null";

  Class<?>[] groups() default {};

  Class<? extends Payload>[] payload() default {};
}
