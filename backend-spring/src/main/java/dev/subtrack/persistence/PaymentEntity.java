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
@Table(name = "payment")
public class PaymentEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  // sqlite-jdbc reports INTEGER PRIMARY KEY as INTEGER; Hibernate expects BIGINT for a Long.
  @Column(name = "id", columnDefinition = "INTEGER")
  private @Nullable Long id;

  @Column(name = "subscription_id", nullable = false, columnDefinition = "INTEGER")
  private long subscriptionId;

  @Column(name = "due_date", nullable = false)
  private LocalDate dueDate = LocalDate.EPOCH;

  @Column(name = "expected_cents", nullable = false, columnDefinition = "INTEGER")
  private long expectedCents;

  @Column(name = "paid_cents", columnDefinition = "INTEGER")
  private @Nullable Long paidCents;

  @Column(name = "paid_date")
  private @Nullable LocalDate paidDate;

  @Column(name = "status", nullable = false)
  private String status = "";

  @Column(name = "source", nullable = false)
  private String source = "";

  @Column(name = "note")
  private @Nullable String note;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt = Instant.EPOCH;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt = Instant.EPOCH;

  public long getId() {
    if (id == null) {
      throw new IllegalStateException("payment is not saved yet");
    }
    return id;
  }

  public long getSubscriptionId() {
    return subscriptionId;
  }

  public void setSubscriptionId(long subscriptionId) {
    this.subscriptionId = subscriptionId;
  }

  public LocalDate getDueDate() {
    return dueDate;
  }

  public void setDueDate(LocalDate dueDate) {
    this.dueDate = dueDate;
  }

  public long getExpectedCents() {
    return expectedCents;
  }

  public void setExpectedCents(long expectedCents) {
    this.expectedCents = expectedCents;
  }

  public @Nullable Long getPaidCents() {
    return paidCents;
  }

  public void setPaidCents(@Nullable Long paidCents) {
    this.paidCents = paidCents;
  }

  public @Nullable LocalDate getPaidDate() {
    return paidDate;
  }

  public void setPaidDate(@Nullable LocalDate paidDate) {
    this.paidDate = paidDate;
  }

  public String getStatus() {
    return status;
  }

  public void setStatus(String status) {
    this.status = status;
  }

  public String getSource() {
    return source;
  }

  public void setSource(String source) {
    this.source = source;
  }

  public @Nullable String getNote() {
    return note;
  }

  public void setNote(@Nullable String note) {
    this.note = note;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public void setCreatedAt(Instant createdAt) {
    this.createdAt = createdAt;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }

  public void setUpdatedAt(Instant updatedAt) {
    this.updatedAt = updatedAt;
  }
}
