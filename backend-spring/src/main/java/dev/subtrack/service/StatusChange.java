package dev.subtrack.service;

import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

public record StatusChange(String status, @Nullable LocalDate on, @Nullable LocalDate endsOn) {}
