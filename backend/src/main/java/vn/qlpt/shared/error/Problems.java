package vn.qlpt.shared.error;

import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import vn.qlpt.shared.web.TraceIdFilter;

/** Builds the RFC 9457 body of SRS 7.1: the standard fields plus code and traceId. */
final class Problems {

  private Problems() {}

  static ProblemDetail of(ErrorCode code, String detail) {
    return build(code.status(), code.name(), code.title(), detail);
  }

  /** Errors raised by the framework. Statuses missing from appendix B use the HTTP status name. */
  static ProblemDetail of(HttpStatusCode status) {
    return switch (status.value()) {
      case 400 -> of(ErrorCode.VALIDATION_ERROR, null);
      case 401 -> of(ErrorCode.UNAUTHENTICATED, null);
      case 404 -> of(ErrorCode.NOT_FOUND, null);
      default -> {
        HttpStatus known = HttpStatus.resolve(status.value());
        yield build(
            status,
            known == null ? "HTTP_" + status.value() : known.name(),
            status.is5xxServerError()
                ? "Hệ thống gặp lỗi, vui lòng thử lại"
                : "Yêu cầu không được chấp nhận",
            null);
      }
    };
  }

  private static ProblemDetail build(
      HttpStatusCode status, String code, String title, String detail) {
    ProblemDetail problem = ProblemDetail.forStatus(status);
    problem.setTitle(title);
    problem.setDetail(detail);
    problem.setProperty("code", code);
    problem.setProperty("traceId", MDC.get(TraceIdFilter.TRACE_ID));
    return problem;
  }
}
