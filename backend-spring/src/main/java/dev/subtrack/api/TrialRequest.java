package dev.subtrack.api;

import java.util.Optional;
import org.jspecify.annotations.Nullable;

interface TrialRequest {

  boolean isTrial();

  @Nullable Optional<String> trialEndDate();
}
