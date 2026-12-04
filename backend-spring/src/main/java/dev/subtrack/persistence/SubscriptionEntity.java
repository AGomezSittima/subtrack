package dev.subtrack.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import org.hibernate.type.NumericBooleanConverter;
import org.jspecify.annotations.Nullable;

@Entity
@Table(name = "subscription")
public class SubscriptionEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  // sqlite-jdbc reports INTEGER PRIMARY KEY as INTEGER; Hibernate expects BIGINT for a Long.
  @Column(name = "id", columnDefinition = "INTEGER")
  private @Nullable Long id;

  @Column(name = "catalog_service_id", columnDefinition = "INTEGER")
  private @Nullable Long catalogServiceId;

  @Column(name = "name", nullable = false)
  private String name = "";

  @Column(name = "category", nullable = false)
  private String category = "";

  @Column(name = "plan_name")
  private @Nullable String planName;

  @Column(name = "price_cents", nullable = false, columnDefinition = "INTEGER")
  private long priceCents;

  @Column(name = "interval_count", nullable = false)
  private int intervalCount;

  @Column(name = "interval_unit", nullable = false)
  private String intervalUnit = "";

  @Column(name = "anchor_date", nullable = false)
  private LocalDate anchorDate = LocalDate.EPOCH;

  @Column(name = "status", nullable = false)
  private String status = "";

  @Column(name = "trial_end_date")
  private @Nullable LocalDate trialEndDate;

  @Column(name = "cancelled_at")
  private @Nullable LocalDate cancelledAt;

  @Column(name = "paused_at")
  private @Nullable LocalDate pausedAt;

  @Column(name = "resumed_on")
  private @Nullable LocalDate resumedOn;

  @Column(name = "ends_on")
  private @Nullable LocalDate endsOn;

  @Column(name = "payment_method")
  private @Nullable String paymentMethod;

  @Convert(converter = NumericBooleanConverter.class)
  @Column(name = "auto_confirm", nullable = false, columnDefinition = "INTEGER")
  private boolean autoConfirm;

  @Convert(converter = NumericBooleanConverter.class)
  @Column(name = "reminders_enabled", nullable = false, columnDefinition = "INTEGER")
  private boolean remindersEnabled;

  @Column(name = "reminder_days")
  private @Nullable Integer reminderDays;

  @Column(name = "website")
  private @Nullable String website;

  @Column(name = "cancel_url")
  private @Nullable String cancelUrl;

  @Column(name = "notes")
  private @Nullable String notes;

  @Column(name = "archived_at")
  private @Nullable Instant archivedAt;

  @Column(name = "unarchived_on")
  private @Nullable LocalDate unarchivedOn;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt = Instant.EPOCH;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt = Instant.EPOCH;

  public long getId() {
    if (id == null) {
      throw new IllegalStateException("subscription is not saved yet");
    }
    return id;
  }

  public @Nullable Long getCatalogServiceId() {
    return catalogServiceId;
  }

  public void setCatalogServiceId(@Nullable Long catalogServiceId) {
    this.catalogServiceId = catalogServiceId;
  }

  public String getName() {
    return name;
  }

  public void setName(String name) {
    this.name = name;
  }

  public String getCategory() {
    return category;
  }

  public void setCategory(String category) {
    this.category = category;
  }

  public @Nullable String getPlanName() {
    return planName;
  }

  public void setPlanName(@Nullable String planName) {
    this.planName = planName;
  }

  public long getPriceCents() {
    return priceCents;
  }

  public void setPriceCents(long priceCents) {
    this.priceCents = priceCents;
  }

  public int getIntervalCount() {
    return intervalCount;
  }

  public void setIntervalCount(int intervalCount) {
    this.intervalCount = intervalCount;
  }

  public String getIntervalUnit() {
    return intervalUnit;
  }

  public void setIntervalUnit(String intervalUnit) {
    this.intervalUnit = intervalUnit;
  }

  public LocalDate getAnchorDate() {
    return anchorDate;
  }

  public void setAnchorDate(LocalDate anchorDate) {
    this.anchorDate = anchorDate;
  }

  public String getStatus() {
    return status;
  }

  public void setStatus(String status) {
    this.status = status;
  }

  public @Nullable LocalDate getTrialEndDate() {
    return trialEndDate;
  }

  public void setTrialEndDate(@Nullable LocalDate trialEndDate) {
    this.trialEndDate = trialEndDate;
  }

  public @Nullable LocalDate getCancelledAt() {
    return cancelledAt;
  }

  public void setCancelledAt(@Nullable LocalDate cancelledAt) {
    this.cancelledAt = cancelledAt;
  }

  public @Nullable LocalDate getPausedAt() {
    return pausedAt;
  }

  public void setPausedAt(@Nullable LocalDate pausedAt) {
    this.pausedAt = pausedAt;
  }

  public @Nullable LocalDate getResumedOn() {
    return resumedOn;
  }

  public void setResumedOn(@Nullable LocalDate resumedOn) {
    this.resumedOn = resumedOn;
  }

  public @Nullable LocalDate getEndsOn() {
    return endsOn;
  }

  public void setEndsOn(@Nullable LocalDate endsOn) {
    this.endsOn = endsOn;
  }

  public @Nullable String getPaymentMethod() {
    return paymentMethod;
  }

  public void setPaymentMethod(@Nullable String paymentMethod) {
    this.paymentMethod = paymentMethod;
  }

  public boolean isAutoConfirm() {
    return autoConfirm;
  }

  public void setAutoConfirm(boolean autoConfirm) {
    this.autoConfirm = autoConfirm;
  }

  public boolean isRemindersEnabled() {
    return remindersEnabled;
  }

  public void setRemindersEnabled(boolean remindersEnabled) {
    this.remindersEnabled = remindersEnabled;
  }

  public @Nullable Integer getReminderDays() {
    return reminderDays;
  }

  public void setReminderDays(@Nullable Integer reminderDays) {
    this.reminderDays = reminderDays;
  }

  public @Nullable String getWebsite() {
    return website;
  }

  public void setWebsite(@Nullable String website) {
    this.website = website;
  }

  public @Nullable String getCancelUrl() {
    return cancelUrl;
  }

  public void setCancelUrl(@Nullable String cancelUrl) {
    this.cancelUrl = cancelUrl;
  }

  public @Nullable String getNotes() {
    return notes;
  }

  public void setNotes(@Nullable String notes) {
    this.notes = notes;
  }

  public @Nullable Instant getArchivedAt() {
    return archivedAt;
  }

  public void setArchivedAt(@Nullable Instant archivedAt) {
    this.archivedAt = archivedAt;
  }

  public @Nullable LocalDate getUnarchivedOn() {
    return unarchivedOn;
  }

  public void setUnarchivedOn(@Nullable LocalDate unarchivedOn) {
    this.unarchivedOn = unarchivedOn;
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
