package vn.qlpt.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.qlpt.auth.SessionService.Tokens;
import vn.qlpt.shared.error.AppException;
import vn.qlpt.shared.error.ErrorCode;
import vn.qlpt.shared.web.CurrentUserId;

/** SRS 7.2, and the invitation of 7.4. */
@RestController
@RequestMapping("/api/v1")
class AuthController {

  private static final String REFRESH_COOKIE = "refresh_token";

  record RegisterRequest(
      @NotBlank String fullName,
      @NotBlank @Email String email,
      @NotNull @ValidPassword String password) {
    RegisterRequest {
      email = Emails.normalize(email);
    }
  }

  record LoginRequest(@NotBlank String email, @NotBlank String password) {
    LoginRequest {
      email = Emails.normalize(email);
    }
  }

  record AcceptInviteRequest(@NotBlank String token, @ValidPassword String password) {}

  record ForgotPasswordRequest(@NotBlank String email) {
    ForgotPasswordRequest {
      email = Emails.normalize(email);
    }
  }

  record ResetPasswordRequest(@NotBlank String token, @NotNull @ValidPassword String password) {}

  record AccountResponse(UUID id, String email, String fullName, Role role) {
    static AccountResponse of(User user) {
      return new AccountResponse(user.getId(), user.getEmail(), user.getFullName(), user.getRole());
    }
  }

  record TokenResponse(String accessToken) {}

  private final AccountService accounts;
  private final SessionService sessions;
  private final InviteService invites;

  AuthController(AccountService accounts, SessionService sessions, InviteService invites) {
    this.accounts = accounts;
    this.sessions = sessions;
    this.invites = invites;
  }

  @PostMapping("/auth/register")
  @ResponseStatus(HttpStatus.CREATED)
  AccountResponse register(@Valid @RequestBody RegisterRequest body) {
    return AccountResponse.of(
        accounts.create(Role.OWNER, body.email(), body.password(), body.fullName().strip()));
  }

  @PostMapping("/auth/login")
  ResponseEntity<TokenResponse> login(
      @Valid @RequestBody LoginRequest body, HttpServletRequest request) {
    return session(accounts.login(body.email(), body.password(), request.getRemoteAddr()));
  }

  @PostMapping("/auth/refresh")
  ResponseEntity<TokenResponse> refresh(
      @CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken) {
    if (refreshToken == null) {
      throw new AppException(ErrorCode.UNAUTHENTICATED);
    }
    return session(sessions.refresh(refreshToken));
  }

  @PostMapping("/auth/logout")
  ResponseEntity<Void> logout(
      @CurrentUserId UUID userId,
      @CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken) {
    if (refreshToken != null) {
      sessions.close(userId, refreshToken);
    }
    return ResponseEntity.noContent()
        .header(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO))
        .build();
  }

  @GetMapping("/me")
  AccountResponse me(@CurrentUserId UUID userId) {
    return AccountResponse.of(accounts.get(userId));
  }

  @PostMapping("/tenants/{id}/invite")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  void invite(@CurrentUserId UUID ownerId, @PathVariable UUID id) {
    invites.invite(ownerId, id);
  }

  @PostMapping("/auth/accept-invite")
  AccountResponse acceptInvite(
      @Valid @RequestBody AcceptInviteRequest body, @AuthenticationPrincipal Jwt login) {
    UUID userId = login == null ? null : UUID.fromString(login.getSubject());
    return AccountResponse.of(invites.accept(body.token(), body.password(), userId));
  }

  @PostMapping("/auth/forgot-password")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  void forgotPassword(@Valid @RequestBody ForgotPasswordRequest body) {
    accounts.forgotPassword(body.email());
  }

  @PostMapping("/auth/reset-password")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  void resetPassword(@Valid @RequestBody ResetPasswordRequest body, HttpServletRequest request) {
    accounts.resetPassword(body.token(), body.password(), request.getRemoteAddr());
  }

  private static ResponseEntity<TokenResponse> session(Tokens tokens) {
    return ResponseEntity.ok()
        .header(HttpHeaders.SET_COOKIE, cookie(tokens.refresh(), SessionService.REFRESH_TOKEN_LIFE))
        .body(new TokenResponse(tokens.access()));
  }

  /** NFR-SEC-05. Sent to /auth only, where it is needed. */
  private static String cookie(String value, Duration maxAge) {
    return ResponseCookie.from(REFRESH_COOKIE, value)
        .httpOnly(true)
        .secure(true)
        .sameSite("Strict")
        .path("/api/v1/auth")
        .maxAge(maxAge)
        .build()
        .toString();
  }
}
