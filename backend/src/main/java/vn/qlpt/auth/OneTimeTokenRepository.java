package vn.qlpt.auth;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

/**
 * Tokens change only while the row they belong to is locked: the profile for invitations, the user
 * for password resets. So a request first asks whose token it is, locks that row, and only then
 * reads the token.
 */
interface OneTimeTokenRepository extends JpaRepository<OneTimeToken, UUID> {

  @Query("select t.tenantId from OneTimeToken t where t.tokenHash = :hash")
  Optional<UUID> findTenantId(String hash);

  @Query("select t.userId from OneTimeToken t where t.tokenHash = :hash")
  Optional<UUID> findUserId(String hash);

  Optional<OneTimeToken> findByTokenHashAndPurpose(String hash, OneTimeToken.Purpose purpose);

  @Modifying
  @Query(
      "update OneTimeToken t set t.expiresAt = :now"
          + " where t.tenantId = :tenantId and t.usedAt is null and t.expiresAt > :now")
  void expireInvites(UUID tenantId, Instant now);

  @Modifying
  @Query(
      "update OneTimeToken t set t.expiresAt = :now"
          + " where t.userId = :userId and t.usedAt is null and t.expiresAt > :now")
  void expireResets(UUID userId, Instant now);
}
