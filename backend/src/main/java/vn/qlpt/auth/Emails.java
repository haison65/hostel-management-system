package vn.qlpt.auth;

import java.util.Locale;

final class Emails {

  private Emails() {}

  /** One person, one spelling: accounts are stored and looked up in this form. */
  static String normalize(String email) {
    return email == null ? null : email.strip().toLowerCase(Locale.ROOT);
  }
}
