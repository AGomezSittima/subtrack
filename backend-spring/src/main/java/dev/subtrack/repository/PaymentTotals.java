package dev.subtrack.repository;

public record PaymentTotals(long count, long paidCents) {

  public static final PaymentTotals NONE = new PaymentTotals(0, 0);
}
