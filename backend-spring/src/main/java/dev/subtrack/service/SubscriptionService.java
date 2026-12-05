package dev.subtrack.service;

import dev.subtrack.billing.PaymentPlanner;
import dev.subtrack.billing.Renewals;
import dev.subtrack.clock.HomeZone;
import dev.subtrack.persistence.PriceChangeEntity;
import dev.subtrack.persistence.SubscriptionEntity;
import dev.subtrack.repository.CatalogRepository;
import dev.subtrack.repository.PaymentRepository;
import dev.subtrack.repository.PaymentTotals;
import dev.subtrack.repository.PriceHistoryRepository;
import dev.subtrack.repository.SubscriptionRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SubscriptionService {

  private static final Map<String, Set<String>> TRANSITIONS =
      Map.of(
          "trial", Set.of("active", "paused", "cancelled"),
          "active", Set.of("paused", "cancelled"),
          "paused", Set.of("active", "cancelled"),
          "cancelled", Set.of("active"));

  private static final Comparator<SubscriptionView> BY_COST =
      Comparator.comparing(SubscriptionView::monthlyEquivalent)
          .reversed()
          .thenComparingLong(SubscriptionView::id);

  private static final Comparator<SubscriptionView> BY_NEXT_RENEWAL =
      Comparator.comparing(
              SubscriptionView::nextRenewalDate, Comparator.nullsLast(Comparator.naturalOrder()))
          .thenComparingLong(SubscriptionView::id);

  private final SubscriptionRepository subscriptions;
  private final PriceHistoryRepository priceHistory;
  private final PaymentRepository payments;
  private final CatalogRepository catalog;
  private final PaymentPlanning planning;
  private final Clock clock;
  private final HomeZone homeZone;

  public SubscriptionService(
      SubscriptionRepository subscriptions,
      PriceHistoryRepository priceHistory,
      PaymentRepository payments,
      CatalogRepository catalog,
      PaymentPlanning planning,
      Clock clock,
      HomeZone homeZone) {
    this.subscriptions = subscriptions;
    this.priceHistory = priceHistory;
    this.payments = payments;
    this.catalog = catalog;
    this.planning = planning;
    this.clock = clock;
    this.homeZone = homeZone;
  }

  @Transactional
  public List<SubscriptionView> search(SubscriptionFilter filter) {
    LocalDate today = homeZone.today();
    List<SubscriptionEntity> rows =
        subscriptions.search(filter.status(), filter.category(), filter.archived());
    List<Long> ids = rows.stream().map(SubscriptionEntity::getId).toList();
    Map<Long, List<PriceChangeEntity>> history =
        priceHistory.findBySubscriptionIdInOrderByEffectiveFrom(ids).stream()
            .collect(Collectors.groupingBy(PriceChangeEntity::getSubscriptionId));
    Map<Long, PaymentTotals> totals = payments.totals(ids);
    List<SubscriptionView> views =
        new ArrayList<>(
            rows.stream()
                .map(row ->
                    SubscriptionViews.of(
                        row,
                        PaymentPlanning.priceChanges(history.getOrDefault(row.getId(), List.of())),
                        totals.getOrDefault(row.getId(), PaymentTotals.NONE),
                        today))
                .toList());
    switch (filter.sort()) {
      case COST -> views.sort(BY_COST);
      case NEXT_RENEWAL -> views.sort(BY_NEXT_RENEWAL);
      case NAME -> {}
    }
    return views;
  }

  @Transactional
  public SubscriptionView get(long id) {
    return view(find(id), homeZone.today());
  }

  @Transactional
  public SubscriptionView create(NewSubscription created) {
    Instant now = clock.instant();
    LocalDate today = homeZone.dateOf(now);
    Long serviceId = created.catalogServiceId();
    List<String> invalid = new ArrayList<>();
    if (serviceId != null && catalog.findById(serviceId).isEmpty()) {
      invalid.add("/catalog_service_id");
    }
    if (created.backfill() && !PaymentPlanner.canBackfill(created.anchorDate(), today)) {
      invalid.add("/backfill");
    }
    check(invalid);
    SubscriptionEntity row = new SubscriptionEntity();
    row.setCatalogServiceId(serviceId);
    row.setName(created.name());
    row.setCategory(created.category());
    row.setPlanName(created.planName());
    row.setPriceCents(created.priceCents());
    row.setIntervalCount(created.intervalCount());
    row.setIntervalUnit(created.intervalUnit());
    row.setAnchorDate(created.anchorDate());
    row.setStatus(created.status());
    row.setTrialEndDate(created.trialEndDate());
    row.setPaymentMethod(created.paymentMethod());
    row.setAutoConfirm(created.autoConfirm());
    row.setRemindersEnabled(created.remindersEnabled());
    row.setReminderDays(created.reminderDays());
    row.setWebsite(created.website());
    row.setCancelUrl(created.cancelUrl());
    row.setNotes(created.notes());
    row.setCreatedAt(now);
    row.setUpdatedAt(now);
    SubscriptionEntity saved = subscriptions.save(row);

    PriceChangeEntity first = new PriceChangeEntity();
    first.setSubscriptionId(saved.getId());
    first.setPriceCents(created.priceCents());
    first.setEffectiveFrom(created.anchorDate());
    first.setCreatedAt(now);
    priceHistory.save(first);

    planning.replan(saved, now, created.backfill());
    return view(saved, today);
  }

  @Transactional
  public SubscriptionView update(long id, SubscriptionChanges changes) {
    Instant now = clock.instant();
    LocalDate today = homeZone.dateOf(now);
    SubscriptionEntity row = find(id);
    check(invalidChanges(row, changes));
    apply(row, changes);
    row.setUpdatedAt(now);
    planning.replan(row, now, false);
    return view(row, today);
  }

  @Transactional
  public void delete(long id) {
    subscriptions.delete(find(id));
  }

  @Transactional
  public SubscriptionView changeStatus(long id, StatusChange change) {
    Instant now = clock.instant();
    LocalDate today = homeZone.dateOf(now);
    SubscriptionEntity row = find(id);
    LocalDate requested = change.on();
    LocalDate on = requested == null ? today : requested;
    LocalDate endsOn = change.endsOn();
    List<String> invalid = new ArrayList<>();
    if (requested != null && (change.status().equals("active") || requested.isAfter(today))) {
      invalid.add("/date");
    }
    if (endsOn != null && (!change.status().equals("cancelled") || endsOn.isBefore(on))) {
      invalid.add("/ends_on");
    }
    check(invalid);
    if (!TRANSITIONS.get(row.getStatus()).contains(change.status())) {
      throw new InvalidStatusTransitionException();
    }
    switch (change.status()) {
      case "paused" -> row.setPausedAt(on);
      case "cancelled" -> {
        row.setCancelledAt(on);
        row.setEndsOn(
            endsOn == null
                ? Renewals.defaultEndsOn(row.getAnchorDate(), PaymentPlanning.intervalOf(row), on)
                : endsOn);
        row.setPausedAt(null);
      }
      default -> {
        if (row.getStatus().equals("paused") || row.getStatus().equals("cancelled")) {
          row.setResumedOn(today);
        }
        row.setPausedAt(null);
        row.setCancelledAt(null);
        row.setEndsOn(null);
      }
    }
    row.setStatus(change.status());
    row.setUpdatedAt(now);
    planning.replan(row, now, false);
    return view(row, today);
  }

  @Transactional
  public SubscriptionView archive(long id) {
    Instant now = clock.instant();
    SubscriptionEntity row = find(id);
    if (row.getArchivedAt() == null) {
      row.setArchivedAt(now);
      row.setUpdatedAt(now);
      planning.replan(row, now, false);
    }
    return view(row, homeZone.dateOf(now));
  }

  @Transactional
  public SubscriptionView unarchive(long id) {
    Instant now = clock.instant();
    LocalDate today = homeZone.dateOf(now);
    SubscriptionEntity row = find(id);
    if (row.getArchivedAt() != null) {
      row.setArchivedAt(null);
      row.setUnarchivedOn(today);
      row.setUpdatedAt(now);
      planning.replan(row, now, false);
    }
    return view(row, today);
  }

  private SubscriptionEntity find(long id) {
    return subscriptions.findById(id).orElseThrow(NotFoundException::new);
  }

  private SubscriptionView view(SubscriptionEntity row, LocalDate today) {
    return SubscriptionViews.of(
        row,
        PaymentPlanning.priceChanges(
            priceHistory.findBySubscriptionIdOrderByEffectiveFrom(row.getId())),
        payments.totals(List.of(row.getId())).getOrDefault(row.getId(), PaymentTotals.NONE),
        today);
  }

  private List<String> invalidChanges(SubscriptionEntity row, SubscriptionChanges changes) {
    List<String> invalid = new ArrayList<>();
    Optional<Long> serviceId = changes.catalogServiceId();
    if (serviceId != null
        && serviceId.isPresent()
        && !serviceId.get().equals(row.getCatalogServiceId())
        && catalog.findById(serviceId.get()).isEmpty()) {
      invalid.add("/catalog_service_id");
    }
    List<String> rescheduled = new ArrayList<>();
    if (changed(changes.anchorDate(), row.getAnchorDate())) {
      rescheduled.add("/anchor_date");
    }
    if (changed(changes.intervalCount(), row.getIntervalCount())) {
      rescheduled.add("/interval_count");
    }
    if (changed(changes.intervalUnit(), row.getIntervalUnit())) {
      rescheduled.add("/interval_unit");
    }
    if (!rescheduled.isEmpty() && payments.hasSettled(row.getId())) {
      invalid.addAll(rescheduled);
    }
    LocalDate anchor = changes.anchorDate();
    if (anchor != null && anchor.isBefore(firstEffectiveFrom(row))) {
      invalid.add("/anchor_date");
    }
    LocalDate endsOn = changes.endsOn();
    LocalDate cancelledAt = row.getCancelledAt();
    if (endsOn != null
        && (!row.getStatus().equals("cancelled")
            || (cancelledAt != null && endsOn.isBefore(cancelledAt)))) {
      invalid.add("/ends_on");
    }
    Optional<LocalDate> trialEndDate = changes.trialEndDate();
    if (trialEndDate != null && trialEndDate.isEmpty() && row.getStatus().equals("trial")) {
      invalid.add("/trial_end_date");
    }
    return invalid;
  }

  private LocalDate firstEffectiveFrom(SubscriptionEntity row) {
    return priceHistory
        .findBySubscriptionIdOrderByEffectiveFrom(row.getId())
        .getFirst()
        .getEffectiveFrom();
  }

  private static boolean changed(@Nullable Object value, Object current) {
    return value != null && !value.equals(current);
  }

  private static void apply(SubscriptionEntity row, SubscriptionChanges changes) {
    if (changes.catalogServiceId() != null) {
      row.setCatalogServiceId(changes.catalogServiceId().orElse(null));
    }
    if (changes.name() != null) {
      row.setName(changes.name());
    }
    if (changes.category() != null) {
      row.setCategory(changes.category());
    }
    if (changes.planName() != null) {
      row.setPlanName(changes.planName().orElse(null));
    }
    if (changes.intervalCount() != null) {
      row.setIntervalCount(changes.intervalCount());
    }
    if (changes.intervalUnit() != null) {
      row.setIntervalUnit(changes.intervalUnit());
    }
    if (changes.anchorDate() != null) {
      row.setAnchorDate(changes.anchorDate());
    }
    if (changes.trialEndDate() != null) {
      row.setTrialEndDate(changes.trialEndDate().orElse(null));
    }
    if (changes.endsOn() != null) {
      row.setEndsOn(changes.endsOn());
    }
    if (changes.paymentMethod() != null) {
      row.setPaymentMethod(changes.paymentMethod().orElse(null));
    }
    if (changes.autoConfirm() != null) {
      row.setAutoConfirm(changes.autoConfirm());
    }
    if (changes.remindersEnabled() != null) {
      row.setRemindersEnabled(changes.remindersEnabled());
    }
    if (changes.reminderDays() != null) {
      row.setReminderDays(changes.reminderDays().orElse(null));
    }
    if (changes.website() != null) {
      row.setWebsite(changes.website().orElse(null));
    }
    if (changes.cancelUrl() != null) {
      row.setCancelUrl(changes.cancelUrl().orElse(null));
    }
    if (changes.notes() != null) {
      row.setNotes(changes.notes().orElse(null));
    }
  }

  private static void check(List<String> pointers) {
    if (!pointers.isEmpty()) {
      throw new InvalidFieldsException(pointers);
    }
  }
}
