package dev.subtrack.repository;

import dev.subtrack.persistence.PaymentEntity;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

public interface PaymentRepository extends Repository<PaymentEntity, Long> {

  List<String> SETTLED = List.of("paid", "skipped", "failed");

  interface TotalsRow {
    long getSubscriptionId();

    long getCount();

    long getPaidCents();
  }

  List<PaymentEntity> findBySubscriptionIdOrderByDueDateAscIdAsc(long subscriptionId);

  @Query(
      nativeQuery = true,
      value =
          "SELECT subscription_id AS subscriptionId, count(id) AS count,"
              + " coalesce(sum(paid_cents), 0) AS paidCents"
              + " FROM payment WHERE subscription_id IN (:ids) GROUP BY subscription_id")
  List<TotalsRow> totalsRows(@Param("ids") Collection<Long> subscriptionIds);

  default Map<Long, PaymentTotals> totals(Collection<Long> subscriptionIds) {
    return totalsRows(subscriptionIds).stream()
        .collect(
            Collectors.toMap(
                TotalsRow::getSubscriptionId,
                row -> new PaymentTotals(row.getCount(), row.getPaidCents())));
  }

  boolean existsBySubscriptionIdAndStatusIn(long subscriptionId, Collection<String> statuses);

  default boolean hasSettled(long subscriptionId) {
    return existsBySubscriptionIdAndStatusIn(subscriptionId, SETTLED);
  }

  PaymentEntity save(PaymentEntity payment);

  void delete(PaymentEntity payment);
}
