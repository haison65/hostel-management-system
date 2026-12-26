package vn.qlpt.auth;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {

  @Query("select t.userId from RefreshToken t where t.tokenHash = :hash")
  Optional<UUID> findUserId(String hash);

  Optional<RefreshToken> findByTokenHash(String hash);

  @Modifying
  @Query(
      "update RefreshToken t set t.revokedAt = :now"
          + " where t.familyId = :familyId and t.revokedAt is null")
  void revokeFamily(UUID familyId, Instant now);

  @Modifying
  @Query(
      "update RefreshToken t set t.revokedAt = :now"
          + " where t.userId = :userId and t.revokedAt is null")
  void revokeAll(UUID userId, Instant now);
}
