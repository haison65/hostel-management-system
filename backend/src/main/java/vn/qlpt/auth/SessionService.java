package vn.qlpt.auth;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.qlpt.shared.error.AppException;
import vn.qlpt.shared.error.ErrorCode;

/** Tokens of logged-in users (FR-AUTH-02). */
@Service
class SessionService {

  static final Duration REFRESH_TOKEN_LIFE = Duration.ofDays(30);
  private static final Duration ACCESS_TOKEN_LIFE = Duration.ofMinutes(15);

  record Tokens(String access, String refresh) {}

  private final UserRepository users;
  private final RefreshTokenRepository refreshTokens;
  private final JwtEncoder jwtEncoder;
  private final Clock clock;
  private final SecureRandom random = new SecureRandom();

  SessionService(
      UserRepository users,
      RefreshTokenRepository refreshTokens,
      JwtEncoder jwtEncoder,
      Clock clock) {
    this.users = users;
    this.refreshTokens = refreshTokens;
    this.jwtEncoder = jwtEncoder;
    this.clock = clock;
  }

  /**
   * Starts a chain after the password was checked against this hash. The hash is compared again
   * under the lock, because a reset may have replaced the password in the meantime.
   */
  @Transactional
  Tokens open(UUID userId, String checkedHash) {
    User user =
        users
            .lock(userId)
            .filter(u -> u.isActive() && u.getPasswordHash().equals(checkedHash))
            .orElseThrow(() -> new AppException(ErrorCode.INVALID_CREDENTIALS));
    return issue(user, UUID.randomUUID(), clock.instant());
  }

  /** Exchanges a refresh token. The revocation after a reuse is kept although the call fails. */
  @Transactional(noRollbackFor = AppException.class)
  Tokens refresh(String rawToken) {
    String hash = Hashes.sha256(rawToken);
    User user = refreshTokens.findUserId(hash).flatMap(users::lock).orElseThrow(this::rejected);
    RefreshToken token = refreshTokens.findByTokenHash(hash).orElseThrow(this::rejected);
    Instant now = clock.instant();
    if (token.isUsed()) {
      // Two people hold this token and one of them stole it. Nobody can tell who, so both leave.
      refreshTokens.revokeFamily(token.getFamilyId(), now);
      throw rejected();
    }
    if (!token.isLive(now) || !user.isActive()) {
      throw rejected();
    }
    token.use(now);
    return issue(user, token.getFamilyId(), now);
  }

  /** Ends the chain of this token, if it belongs to the user. */
  @Transactional
  void close(UUID userId, String rawToken) {
    String hash = Hashes.sha256(rawToken);
    refreshTokens
        .findUserId(hash)
        .filter(userId::equals)
        .flatMap(users::lock)
        .flatMap(user -> refreshTokens.findByTokenHash(hash))
        .ifPresent(token -> refreshTokens.revokeFamily(token.getFamilyId(), clock.instant()));
  }

  private Tokens issue(User user, UUID familyId, Instant now) {
    byte[] bytes = new byte[32];
    random.nextBytes(bytes);
    String refresh = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    refreshTokens.save(
        new RefreshToken(
            user.getId(), familyId, Hashes.sha256(refresh), now.plus(REFRESH_TOKEN_LIFE), now));
    JwtClaimsSet claims =
        JwtClaimsSet.builder()
            .subject(user.getId().toString())
            .claim("role", user.getRole().name())
            .issuedAt(now)
            .expiresAt(now.plus(ACCESS_TOKEN_LIFE))
            .build();
    String access =
        jwtEncoder
            .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
            .getTokenValue();
    return new Tokens(access, refresh);
  }

  private AppException rejected() {
    return new AppException(ErrorCode.UNAUTHENTICATED);
  }
}
