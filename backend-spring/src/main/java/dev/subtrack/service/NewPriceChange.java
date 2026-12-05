package dev.subtrack.service;

import java.time.LocalDate;

public record NewPriceChange(long priceCents, LocalDate effectiveFrom) {}
