package vn.qlpt.auth;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "one_time_tokens")
class OneTimeToken {

  enum Purpose {
    TENANT_INVITE(Duration.ofHours(72)),
    PASSWORD_RESET(Duration.ofMinutes(30));

    final Duration life;

    Purpose(Duration life) {
      this.life = life;
    }
  }

  @Id private UUID id;

  @Enumerated(EnumType.STRING)
  private Purpose purpose;

  private UUID userId;
  private UUID tenantId;
  private String tokenHash;
  private Instant expiresAt;
  private Instant usedAt;
  private Instant createdAt;

  protected OneTimeToken() {}

  OneTimeToken(
      UUID id, Purpose purpose, UUID userId, UUID tenantId, String tokenHash, Instant now) {
    this.id = id;
    this.purpose = purpose;
    this.userId = userId;
    this.tenantId = tenantId;
    this.tokenHash = tokenHash;
    this.expiresAt = now.plus(purpose.life);
    this.createdAt = now;
  }

  boolean isUsable(Instant now) {
    return usedAt == null && expiresAt.isAfter(now);
  }

  void use(Instant now) {
    usedAt = now;
  }

  UUID getId() {
    return id;
  }
}
