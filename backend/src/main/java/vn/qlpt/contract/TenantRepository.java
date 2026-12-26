package vn.qlpt.contract;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.Repository;

interface TenantRepository extends Repository<Tenant, UUID> {

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  Optional<Tenant> findByIdAndOwnerId(UUID id, UUID ownerId);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  Optional<Tenant> findById(UUID id);

  void flush();
}
