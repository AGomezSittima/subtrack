package dev.subtrack.service;

import dev.subtrack.clock.HomeZone;
import dev.subtrack.clock.SettableClock;
import dev.subtrack.repository.PaymentRepository;
import dev.subtrack.repository.SubscriptionRepository;
import dev.subtrack.repository.TemplateRepository;
import java.time.Instant;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@ConditionalOnBooleanProperty("subtrack.test-mode")
public class AdminService {

  private final TemplateRepository template;
  private final SettableClock clock;
  private final HomeZone homeZone;
  private final SubscriptionRepository subscriptions;
  private final PaymentRepository payments;

  public AdminService(
      TemplateRepository template,
      SettableClock clock,
      HomeZone homeZone,
      SubscriptionRepository subscriptions,
      PaymentRepository payments) {
    this.template = template;
    this.clock = clock;
    this.homeZone = homeZone;
    this.subscriptions = subscriptions;
    this.payments = payments;
  }

  public void reset() {
    template.restore();
    clock.unpin();
    homeZone.reload();
  }

  public void setClock(Instant now) {
    clock.pin(now);
  }

  @Transactional
  public List<PaymentView> payments(long subscriptionId) {
    return subscriptions
        .findById(subscriptionId)
        .map(subscription ->
            payments.findBySubscriptionIdOrderByDueDateAscIdAsc(subscriptionId).stream()
                .map(row -> PaymentView.of(row, subscription.getName()))
                .toList())
        .orElse(List.of());
  }
}
