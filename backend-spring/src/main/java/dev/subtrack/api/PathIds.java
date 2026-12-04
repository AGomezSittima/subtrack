package dev.subtrack.api;

import java.math.BigInteger;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

final class PathIds {

  private static final Pattern INTEGER = Pattern.compile("-?[0-9]+");
  private static final BigInteger INT64_MAX = BigInteger.valueOf(Long.MAX_VALUE);

  private PathIds() {}

  record IdIssue(IssueCode code, @Nullable Map<String, Object> params) {}

  static long parse(String text) {
    IdIssue issue = issue(text);
    if (issue != null) {
      throw new ProblemException(
          ProblemType.VALIDATION_ERROR,
          null,
          List.of(new ValidationIssue("path", "/id", issue.code(), issue.params())));
    }
    return Long.parseLong(text);
  }

  static @Nullable IdIssue issue(String text) {
    if (!INTEGER.matcher(text).matches()) {
      return new IdIssue(IssueCode.TYPE, null);
    }
    BigInteger value = new BigInteger(text);
    if (value.signum() <= 0) {
      return new IdIssue(IssueCode.MINIMUM, Map.of("minimum", 1L));
    }
    if (value.compareTo(INT64_MAX) > 0) {
      return new IdIssue(IssueCode.MAXIMUM, Map.of("maximum", Long.MAX_VALUE));
    }
    return null;
  }
}
