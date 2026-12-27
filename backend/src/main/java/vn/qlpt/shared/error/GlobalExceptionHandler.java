package vn.qlpt.shared.error;

import java.util.List;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

  private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

  record FieldProblem(String field, String message) {}

  @ExceptionHandler
  ProblemDetail handle(AppException ex) {
    return Problems.of(ex.code(), ex.getMessage());
  }

  @ExceptionHandler
  ProblemDetail handle(InvalidFieldException ex) {
    return invalid(List.of(new FieldProblem(ex.field(), ex.getMessage())));
  }

  @ExceptionHandler
  ProblemDetail handle(AuthenticationException ex) {
    return Problems.of(ErrorCode.UNAUTHENTICATED, null);
  }

  /** The wrong role gets the same answer as a missing page (AT-01). */
  @ExceptionHandler
  ProblemDetail handle(AccessDeniedException ex) {
    return Problems.of(ErrorCode.NOT_FOUND, null);
  }

  /** The cause goes to the log only. The client gets the trace id to look it up. */
  @ExceptionHandler
  ProblemDetail handle(Exception ex) {
    log.error("Unexpected error", ex);
    return Problems.of(HttpStatus.INTERNAL_SERVER_ERROR);
  }

  @Override
  protected ResponseEntity<Object> handleMethodArgumentNotValid(
      MethodArgumentNotValidException ex,
      HttpHeaders headers,
      HttpStatusCode status,
      WebRequest request) {
    return invalid(
        ex,
        ex.getBindingResult().getAllErrors().stream()
            .map(e ->
                e instanceof FieldError f
                    ? new FieldProblem(f.getField(), message(f))
                    : new FieldProblem(e.getObjectName(), e.getDefaultMessage())),
        headers,
        request);
  }

  @Override
  protected ResponseEntity<Object> handleHandlerMethodValidationException(
      HandlerMethodValidationException ex,
      HttpHeaders headers,
      HttpStatusCode status,
      WebRequest request) {
    if (status.is5xxServerError()) { // an invalid return value is our bug, not the client's
      return handleExceptionInternal(ex, null, headers, status, request);
    }
    return invalid(
        ex,
        ex.getParameterValidationResults().stream()
            .flatMap(result ->
                result.getResolvableErrors().stream()
                    .map(e ->
                        new FieldProblem(
                            fieldName(e, result.getMethodParameter().getParameterName()),
                            e.getDefaultMessage()))),
        headers,
        request);
  }

  /** The default message for "page=abc" talks about Java types. */
  private static String message(FieldError error) {
    return error.isBindingFailure() ? "Không đúng định dạng" : error.getDefaultMessage();
  }

  private static String fieldName(MessageSourceResolvable error, String parameter) {
    return error instanceof FieldError f ? f.getField() : parameter;
  }

  private ResponseEntity<Object> invalid(
      Exception ex, Stream<FieldProblem> errors, HttpHeaders headers, WebRequest request) {
    return handleExceptionInternal(
        ex, invalid(errors.toList()), headers, HttpStatus.BAD_REQUEST, request);
  }

  private static ProblemDetail invalid(List<FieldProblem> errors) {
    ProblemDetail problem = Problems.of(ErrorCode.VALIDATION_ERROR, null);
    problem.setProperty("errors", errors);
    return problem;
  }

  /** Every error Spring MVC raises itself ends here, so none of them escapes the format. */
  @Override
  protected ResponseEntity<Object> handleExceptionInternal(
      Exception ex, Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
    if (status.is5xxServerError()) {
      log.error("Unexpected error", ex);
    }
    boolean ours =
        body instanceof ProblemDetail p
            && p.getProperties() != null
            && p.getProperties().containsKey("code");
    return super.handleExceptionInternal(
        ex, ours ? body : Problems.of(status), headers, status, request);
  }
}
