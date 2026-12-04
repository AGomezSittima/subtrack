package dev.subtrack.api;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target({ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = TrialEndDateRequiredValidator.class)
public @interface TrialEndDateRequired {

  String message() default "a trial needs trial_end_date";

  Class<?>[] groups() default {};

  Class<? extends Payload>[] payload() default {};
}
