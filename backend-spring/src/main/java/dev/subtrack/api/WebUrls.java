package dev.subtrack.api;

final class WebUrls {

  // JSON Schema's \S (ECMA-262): Java's \S treats every non-ASCII space as text.
  static final String PATTERN =
      "^https?://[^\\t\\n\\u000B\\f\\r \\u00A0\\u1680\\u2000-\\u200A\\u2028\\u2029\\u202F\\u205F\\u3000\\uFEFF]+$";

  private WebUrls() {}
}
