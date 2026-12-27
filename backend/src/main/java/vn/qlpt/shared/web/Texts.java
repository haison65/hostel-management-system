package vn.qlpt.shared.web;

import java.util.Optional;

/** Cleans what people type, before it is checked. */
public final class Texts {

  private Texts() {}

  public static String strip(String text) {
    return text == null ? null : text.strip();
  }

  /** A web form sends an empty text for a field that was left empty. */
  public static String emptyToNull(String text) {
    return text == null || text.isBlank() ? null : text.strip();
  }

  /** For PATCH: null keeps the value, an empty Optional removes it. */
  public static Optional<String> emptyToRemoved(Optional<String> text) {
    return text == null ? null : text.map(Texts::emptyToNull);
  }
}
