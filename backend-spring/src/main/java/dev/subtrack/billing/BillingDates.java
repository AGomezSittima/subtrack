package dev.subtrack.billing;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

public final class BillingDates {

  private BillingDates() {}

  public static LocalDate billingDate(LocalDate anchor, Interval interval, int n) {
    if (n < 0) {
      throw new BillingInputException(BillingErrorCode.NEGATIVE_INDEX);
    }
    long steps = (long) n * interval.count();
    return switch (interval.unit()) {
      case DAY -> anchor.plusDays(steps);
      case WEEK -> anchor.plusWeeks(steps);
      case MONTH -> anchor.plusMonths(steps);
      case YEAR -> anchor.plusMonths(steps * Interval.MONTHS_IN_A_YEAR);
    };
  }

  public static List<LocalDate> billingDates(LocalDate anchor, Interval interval, int count) {
    return IntStream.rangeClosed(1, count).mapToObj(n -> billingDate(anchor, interval, n)).toList();
  }

  public static List<LocalDate> billingDatesBetween(
      LocalDate anchor, Interval interval, LocalDate start, LocalDate end) {
    List<LocalDate> dates = new ArrayList<>();
    for (int n = firstIndexOnOrAfter(anchor, interval, start); ; n++) {
      LocalDate due = billingDate(anchor, interval, n);
      if (due.isAfter(end)) {
        return dates;
      }
      dates.add(due);
    }
  }

  public static LocalDate firstBillingDateOnOrAfter(
      LocalDate anchor, Interval interval, LocalDate day) {
    return billingDate(anchor, interval, firstIndexOnOrAfter(anchor, interval, day));
  }

  public static boolean isBillingDate(LocalDate anchor, Interval interval, LocalDate day) {
    return firstBillingDateOnOrAfter(anchor, interval, day).equals(day);
  }

  private static int firstIndexOnOrAfter(LocalDate anchor, Interval interval, LocalDate day) {
    long n =
        switch (interval.unit()) {
          case DAY -> Math.ceilDiv(ChronoUnit.DAYS.between(anchor, day), interval.count());
          case WEEK -> Math.ceilDiv(ChronoUnit.DAYS.between(anchor, day), 7L * interval.count());
          case MONTH, YEAR -> {
            long span =
                (long) interval.count()
                    * (interval.unit() == IntervalUnit.YEAR ? Interval.MONTHS_IN_A_YEAR : 1);
            long months =
                (long) (day.getYear() - anchor.getYear()) * Interval.MONTHS_IN_A_YEAR
                    + day.getMonthValue()
                    - anchor.getMonthValue();
            yield Math.ceilDiv(months, span);
          }
        };
    int index = Math.toIntExact(Math.max(n, 0));
    while (billingDate(anchor, interval, index).isBefore(day)) {
      index++;
    }
    return index;
  }
}
