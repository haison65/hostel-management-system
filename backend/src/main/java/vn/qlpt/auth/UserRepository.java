package vn.qlpt.auth;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

interface UserRepository extends JpaRepository<User, UUID> {

  /** The email must be normalized. lower() lets the query use the unique index. */
  @Query("select u from User u where lower(u.email) = :email")
  Optional<User> findByEmail(String email);

  /**
   * Everything that opens or closes sessions of a user locks this row first, so that a session
   * cannot slip through while another request ends them all.
   */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select u from User u where u.id = :id")
  Optional<User> lock(UUID id);
}
