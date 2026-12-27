package vn.qlpt.shared.error;

import java.util.function.Supplier;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;

/** Duplicates are found by the UNIQUE constraints of the database, not by looking first (BR-21). */
public final class Constraints {

  private Constraints() {}

  public static boolean isViolated(DataIntegrityViolationException ex, String constraint) {
    return ex.getCause() instanceof ConstraintViolationException cause
        && constraint.equals(cause.getConstraintName());
  }

  /** Runs a write that reaches the database at once, and explains a violation of the constraint. */
  public static void unique(String constraint, Runnable write, Supplier<AppException> explanation) {
    try {
      write.run();
    } catch (DataIntegrityViolationException ex) {
      throw isViolated(ex, constraint) ? explanation.get() : ex;
    }
  }
}
