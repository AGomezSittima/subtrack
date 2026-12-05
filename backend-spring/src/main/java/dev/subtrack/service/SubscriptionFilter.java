package dev.subtrack.service;

import org.jspecify.annotations.Nullable;

public record SubscriptionFilter(
    @Nullable String status, @Nullable String category, boolean archived, SubscriptionSort sort) {}
