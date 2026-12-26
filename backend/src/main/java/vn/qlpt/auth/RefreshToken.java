package vn.qlpt.auth;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** One link of a chain. All tokens that descend from the same login share the family id. */
@Entity
@Table(name = "refresh_tokens")
class RefreshToken {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  private UUID userId;
  private UUID familyId;
  private String tokenHash;
  private Instant expiresAt;
  private Instant usedAt;
  private Instant revokedAt;
  private Instant createdAt;

  protected RefreshToken() {}

  RefreshToken(UUID userId, UUID familyId, String tokenHash, Instant expiresAt, Instant now) {
    this.userId = userId;
    this.familyId = familyId;
    this.tokenHash = tokenHash;
    this.expiresAt = expiresAt;
    this.createdAt = now;
  }

  void use(Instant now) {
    usedAt = now;
  }

  boolean isUsed() {
    return usedAt != null;
  }

  boolean isLive(Instant now) {
    return revokedAt == null && expiresAt.isAfter(now);
  }

  UUID getFamilyId() {
    return familyId;
  }
}
