package vn.qlpt.shared.error;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;

/** Duplicates are found by the UNIQUE constraints of the database, not by looking first (BR-21). */
public final class Constraints {

  private Constraints() {}

  public static boolean isViolated(DataIntegrityViolationException ex, String constraint) {
    return ex.getCause() instanceof ConstraintViolationException cause
        && constraint.equals(cause.getConstraintName());
  }
}
