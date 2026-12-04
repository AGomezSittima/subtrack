package dev.subtrack.repository;

import dev.subtrack.persistence.PriceChangeEntity;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import org.springframework.data.repository.Repository;

public interface PriceHistoryRepository extends Repository<PriceChangeEntity, Long> {

  List<PriceChangeEntity> findBySubscriptionIdOrderByEffectiveFrom(long subscriptionId);

  List<PriceChangeEntity> findBySubscriptionIdInOrderByEffectiveFrom(
      Collection<Long> subscriptionIds);

  boolean existsBySubscriptionIdAndEffectiveFrom(long subscriptionId, LocalDate effectiveFrom);

  PriceChangeEntity save(PriceChangeEntity change);
}
