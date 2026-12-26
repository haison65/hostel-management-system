package vn.qlpt.shared.error;

/** A business rule was broken. The detail is shown to the user, so it is written in Vietnamese. */
public class AppException extends RuntimeException {

  private final ErrorCode code;

  /** For codes whose title says it all. */
  public AppException(ErrorCode code) {
    this(code, null);
  }

  public AppException(ErrorCode code, String detail) {
    super(detail);
    this.code = code;
  }

  public ErrorCode code() {
    return code;
  }
}
