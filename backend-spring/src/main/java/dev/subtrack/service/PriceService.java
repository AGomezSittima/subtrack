package dev.subtrack.service;

import dev.subtrack.persistence.PriceChangeEntity;
import dev.subtrack.persistence.SubscriptionEntity;
import dev.subtrack.repository.PriceHistoryRepository;
import dev.subtrack.repository.SubscriptionRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PriceService {

  private final SubscriptionRepository subscriptions;
  private final PriceHistoryRepository priceHistory;
  private final PaymentPlanning planning;
  private final Clock clock;

  public PriceService(
      SubscriptionRepository subscriptions,
      PriceHistoryRepository priceHistory,
      PaymentPlanning planning,
      Clock clock) {
    this.subscriptions = subscriptions;
    this.priceHistory = priceHistory;
    this.planning = planning;
    this.clock = clock;
  }

  @Transactional
  public List<PriceEntry> history(long subscriptionId) {
    find(subscriptionId);
    return priceHistory.findBySubscriptionIdOrderByEffectiveFrom(subscriptionId).stream()
        .map(PriceService::entry)
        .toList();
  }

  @Transactional
  public PriceEntry add(long subscriptionId, NewPriceChange change) {
    Instant now = clock.instant();
    SubscriptionEntity subscription = find(subscriptionId);
    if (change.effectiveFrom().isBefore(subscription.getAnchorDate())) {
      throw new InvalidFieldsException(List.of("/effective_from"));
    }
    if (priceHistory.existsBySubscriptionIdAndEffectiveFrom(
        subscriptionId, change.effectiveFrom())) {
      throw new PriceChangeExistsException();
    }
    PriceChangeEntity row = new PriceChangeEntity();
    row.setSubscriptionId(subscriptionId);
    row.setPriceCents(change.priceCents());
    row.setEffectiveFrom(change.effectiveFrom());
    row.setCreatedAt(now);
    PriceChangeEntity saved = priceHistory.save(row);
    subscription.setUpdatedAt(now);
    planning.replan(subscription, now, false);
    return entry(saved);
  }

  private SubscriptionEntity find(long subscriptionId) {
    return subscriptions.findById(subscriptionId).orElseThrow(NotFoundException::new);
  }

  private static PriceEntry entry(PriceChangeEntity row) {
    return new PriceEntry(
        row.getId(),
        row.getSubscriptionId(),
        row.getPriceCents(),
        row.getEffectiveFrom(),
        row.getCreatedAt());
  }
}
