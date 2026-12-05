package dev.subtrack.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

@Entity
@Table(name = "price_history")
public class PriceChangeEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  // sqlite-jdbc reports INTEGER PRIMARY KEY as INTEGER; Hibernate expects BIGINT for a Long.
  @Column(name = "id", columnDefinition = "INTEGER")
  private @Nullable Long id;

  @Column(name = "subscription_id", nullable = false, columnDefinition = "INTEGER")
  private long subscriptionId;

  @Column(name = "price_cents", nullable = false, columnDefinition = "INTEGER")
  private long priceCents;

  @Column(name = "effective_from", nullable = false)
  private LocalDate effectiveFrom = LocalDate.EPOCH;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt = Instant.EPOCH;

  public long getId() {
    if (id == null) {
      throw new IllegalStateException("price change is not saved yet");
    }
    return id;
  }

  public long getSubscriptionId() {
    return subscriptionId;
  }

  public void setSubscriptionId(long subscriptionId) {
    this.subscriptionId = subscriptionId;
  }

  public long getPriceCents() {
    return priceCents;
  }

  public void setPriceCents(long priceCents) {
    this.priceCents = priceCents;
  }

  public LocalDate getEffectiveFrom() {
    return effectiveFrom;
  }

  public void setEffectiveFrom(LocalDate effectiveFrom) {
    this.effectiveFrom = effectiveFrom;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public void setCreatedAt(Instant createdAt) {
    this.createdAt = createdAt;
  }
}
