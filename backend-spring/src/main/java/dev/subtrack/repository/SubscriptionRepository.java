package dev.subtrack.repository;

import dev.subtrack.persistence.SubscriptionEntity;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

public interface SubscriptionRepository extends Repository<SubscriptionEntity, Long> {

  @Query(
      nativeQuery = true,
      value =
          "SELECT * FROM subscription"
              + " WHERE ((:archived AND archived_at IS NOT NULL)"
              + " OR (NOT :archived AND archived_at IS NULL))"
              + " AND (:status IS NULL OR status = :status)"
              + " AND (:category IS NULL OR category = :category)"
              + " ORDER BY name COLLATE NOCASE, id")
  List<SubscriptionEntity> search(
      @Param("status") @Nullable String status,
      @Param("category") @Nullable String category,
      @Param("archived") boolean archived);

  Optional<SubscriptionEntity> findById(long id);

  SubscriptionEntity save(SubscriptionEntity subscription);

  void delete(SubscriptionEntity subscription);
}
