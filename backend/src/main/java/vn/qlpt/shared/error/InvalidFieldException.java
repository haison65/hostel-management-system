package vn.qlpt.shared.error;

/**
 * Input that no annotation can judge, because the answer depends on other fields or on the
 * database. The message is shown next to the field, in Vietnamese.
 */
public class InvalidFieldException extends AppException {

  private final String field;

  public InvalidFieldException(String field, String message) {
    super(ErrorCode.VALIDATION_ERROR, message);
    this.field = field;
  }

  public String field() {
    return field;
  }
}
