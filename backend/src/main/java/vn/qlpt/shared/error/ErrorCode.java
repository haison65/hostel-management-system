package vn.qlpt.shared.error;

import org.springframework.http.HttpStatus;

/** Error codes of SRS appendix B. Each phase adds the codes it uses. */
public enum ErrorCode {
  VALIDATION_ERROR(HttpStatus.BAD_REQUEST, "Dữ liệu gửi lên chưa hợp lệ"),
  TOKEN_INVALID(HttpStatus.BAD_REQUEST, "Liên kết không dùng được"),
  UNAUTHENTICATED(HttpStatus.UNAUTHORIZED, "Bạn cần đăng nhập"),
  INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "Sai email hoặc mật khẩu"),
  NOT_FOUND(HttpStatus.NOT_FOUND, "Không tìm thấy dữ liệu"),
  EMAIL_TAKEN(HttpStatus.CONFLICT, "Email đã có người dùng"),
  HAS_OPEN_CONTRACT(HttpStatus.CONFLICT, "Vẫn còn hợp đồng chưa kết thúc"),
  PRICE_IN_USE(HttpStatus.CONFLICT, "Giá này đã nằm trong hóa đơn phát hành"),
  CONSENT_REQUIRED(HttpStatus.UNPROCESSABLE_CONTENT, "Cần người thuê đồng ý"),
  TOO_MANY_ATTEMPTS(HttpStatus.TOO_MANY_REQUESTS, "Đăng nhập sai quá nhiều lần");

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
