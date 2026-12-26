package vn.qlpt.auth;

import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.qlpt.notification.NotificationKind;
import vn.qlpt.notification.NotificationService;
import vn.qlpt.shared.error.AppException;
import vn.qlpt.shared.error.ErrorCode;

/**
 * Links that arrive by email and work once. The token is computed from the id of its row and the
 * key of the server. So neither one_time_tokens nor the email queue contains it, and the sender
 * rebuilds it when the email leaves.
 */
@Service
@Transactional(propagation = Propagation.MANDATORY)
class OneTimeTokenService {

  private final OneTimeTokenRepository tokens;
  private final NotificationService notifications;
  private final SigningKey key;
  private final Clock clock;

  OneTimeTokenService(
      OneTimeTokenRepository tokens,
      NotificationService notifications,
      SigningKey key,
      Clock clock) {
    this.tokens = tokens;
    this.notifications = notifications;
    this.key = key;
    this.clock = clock;
  }

  /** The caller holds the lock on the profile. Earlier invitations of it stop working. */
  void sendInvite(UUID tenantId, String email) {
    tokens.expireInvites(tenantId, clock.instant());
    send(OneTimeToken.Purpose.TENANT_INVITE, NotificationKind.TENANT_INVITE, null, tenantId, email);
  }

  /** The caller holds the lock on the user. Earlier links of the user stop working. */
  void sendReset(UUID userId, String email) {
    tokens.expireResets(userId, clock.instant());
    send(OneTimeToken.Purpose.PASSWORD_RESET, NotificationKind.PASSWORD_RESET, userId, null, email);
  }

  private void send(
      OneTimeToken.Purpose purpose,
      NotificationKind kind,
      UUID userId,
      UUID tenantId,
      String email) {
    UUID id = UUID.randomUUID();
    tokens.save(
        new OneTimeToken(
            id, purpose, userId, tenantId, Hashes.sha256(rawToken(id)), clock.instant()));
    notifications.enqueue(kind, dedupeKey(id), email, Map.of("tokenId", id.toString()));
  }

  /** The profile to lock before {@link #consume}. */
  UUID tenantOf(String rawToken) {
    return tokens.findTenantId(Hashes.sha256(rawToken)).orElseThrow(OneTimeTokenService::invalid);
  }

  /** The user to lock before {@link #consume}. */
  UUID userOf(String rawToken) {
    return tokens.findUserId(Hashes.sha256(rawToken)).orElseThrow(OneTimeTokenService::invalid);
  }

  /** Marks the token as used. If the caller fails later, its rollback makes it usable again. */
  OneTimeToken consume(String rawToken, OneTimeToken.Purpose purpose) {
    Instant now = clock.instant();
    OneTimeToken token =
        tokens
            .findByTokenHashAndPurpose(Hashes.sha256(rawToken), purpose)
            .filter(t -> t.isUsable(now))
            .orElseThrow(OneTimeTokenService::invalid);
    token.use(now);
    return token;
  }

  /** The address this token was sent to. */
  String recipientOf(OneTimeToken token) {
    return notifications
        .recipientOf(dedupeKey(token.getId()))
        .orElseThrow(OneTimeTokenService::invalid);
  }

  static AppException invalid() {
    return new AppException(
        ErrorCode.TOKEN_INVALID,
        "Liên kết sai, đã được dùng hoặc đã hết hạn. Hãy xin liên kết mới");
  }

  private String rawToken(UUID id) {
    return Base64.getUrlEncoder().withoutPadding().encodeToString(key.hmac("one-time-token:" + id));
  }

  /** SRS appendix F */
  private static String dedupeKey(UUID id) {
    return "token:" + id;
  }
}
