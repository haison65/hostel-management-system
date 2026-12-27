package vn.qlpt.property;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

interface BankAccountRepository extends JpaRepository<BankAccount, UUID> {

  Optional<BankAccount> findByIdAndOwnerId(UUID id, UUID ownerId);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select a from BankAccount a where a.id = :id and a.ownerId = :ownerId")
  Optional<BankAccount> lock(UUID id, UUID ownerId);

  Page<BankAccount> findByOwnerIdOrderByActiveDescCreatedAtAscIdAsc(UUID ownerId, Pageable page);
}
