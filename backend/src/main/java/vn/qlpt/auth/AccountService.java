package vn.qlpt.auth;

import java.time.Clock;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.qlpt.auth.SessionService.Tokens;
import vn.qlpt.shared.error.AppException;
import vn.qlpt.shared.error.Constraints;
import vn.qlpt.shared.error.ErrorCode;

/** Accounts and passwords (FR-AUTH-01, FR-AUTH-02, FR-AUTH-05). Emails arrive normalized. */
@Service
class AccountService {

  private final UserRepository users;
  private final RefreshTokenRepository refreshTokens;
  private final SessionService sessions;
  private final OneTimeTokenService oneTimeTokens;
  private final LoginAttempts attempts;
  private final PasswordEncoder passwordEncoder;
  private final Clock clock;

  /** Compared when the email is unknown, so that the answer takes as long as for a known one. */
  private final String hashOfNobody;

  AccountService(
      UserRepository users,
      RefreshTokenRepository refreshTokens,
      SessionService sessions,
      OneTimeTokenService oneTimeTokens,
      LoginAttempts attempts,
      PasswordEncoder passwordEncoder,
      Clock clock) {
    this.users = users;
    this.refreshTokens = refreshTokens;
    this.sessions = sessions;
    this.oneTimeTokens = oneTimeTokens;
    this.attempts = attempts;
    this.passwordEncoder = passwordEncoder;
    this.clock = clock;
    this.hashOfNobody = passwordEncoder.encode(UUID.randomUUID().toString());
  }

  User create(Role role, String email, String password, String fullName) {
    try {
      return users.saveAndFlush(
          new User(role, email, passwordEncoder.encode(password), fullName, clock.instant()));
    } catch (DataIntegrityViolationException ex) {
      if (Constraints.isViolated(ex, "uq_users_email")) {
        throw new AppException(ErrorCode.EMAIL_TAKEN, "Hãy đăng nhập, hoặc dùng một email khác");
      }
      throw ex;
    }
  }

  @Transactional(readOnly = true)
  User get(UUID id) {
    return users.findById(id).orElseThrow(() -> new AppException(ErrorCode.UNAUTHENTICATED));
  }

  /** Not one transaction: BCrypt is slow on purpose and must not hold a database connection. */
  Tokens login(String email, String password, String ip) {
    attempts.begin(email, ip);
    User user = users.findByEmail(email).orElse(null);
    String hash = user == null ? hashOfNobody : user.getPasswordHash();
    if (!passwordEncoder.matches(password, hash) || user == null) {
      throw new AppException(ErrorCode.INVALID_CREDENTIALS);
    }
    Tokens tokens = sessions.open(user.getId(), hash);
    attempts.clear(email, ip);
    return tokens;
  }

  /** Silent when there is no such account. */
  @Transactional
  void forgotPassword(String email) {
    users
        .findByEmail(email)
        .map(User::getId)
        .flatMap(users::lock)
        .filter(User::isActive)
        .ifPresent(user -> oneTimeTokens.sendReset(user.getId(), user.getEmail()));
  }

  @Transactional
  void resetPassword(String token, String password, String ip) {
    UUID userId = oneTimeTokens.userOf(token);
    User user = users.lock(userId).filter(User::isActive).orElseThrow(OneTimeTokenService::invalid);
    oneTimeTokens.consume(token, OneTimeToken.Purpose.PASSWORD_RESET);
    user.changePassword(passwordEncoder.encode(password), clock.instant());
    refreshTokens.revokeAll(userId, clock.instant());
    // The failures were about the old password
    attempts.clear(user.getEmail(), ip);
  }
}
