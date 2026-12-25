package vn.qlpt.shared.error;

import org.springframework.http.HttpStatus;

/** Error codes of SRS appendix B. Each phase adds the codes it uses. */
public enum ErrorCode {
  VALIDATION_ERROR(HttpStatus.BAD_REQUEST, "Dữ liệu gửi lên chưa hợp lệ"),
  UNAUTHENTICATED(HttpStatus.UNAUTHORIZED, "Bạn cần đăng nhập"),
  NOT_FOUND(HttpStatus.NOT_FOUND, "Không tìm thấy dữ liệu");

  private final HttpStatus status;
  private final String title;

  ErrorCode(HttpStatus status, String title) {
    this.status = status;
    this.title = title;
  }

  public HttpStatus status() {
    return status;
  }

  public String title() {
    return title;
  }
}
