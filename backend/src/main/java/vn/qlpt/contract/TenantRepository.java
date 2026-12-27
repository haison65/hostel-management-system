package vn.qlpt.contract;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

interface TenantRepository extends Repository<Tenant, UUID> {

  Tenant save(Tenant tenant);

  Optional<Tenant> findByIdAndOwnerId(UUID id, UUID ownerId);

  Page<Tenant> findByOwnerIdOrderByFullNameAscIdAsc(UUID ownerId, Pageable page);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select t from Tenant t where t.id = :id and t.ownerId = :ownerId")
  Optional<Tenant> lock(UUID id, UUID ownerId);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select t from Tenant t where t.id = :id")
  Optional<Tenant> lock(UUID id);

  void flush();
}
