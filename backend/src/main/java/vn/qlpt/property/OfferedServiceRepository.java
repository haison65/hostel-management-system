package vn.qlpt.property;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

interface OfferedServiceRepository extends JpaRepository<OfferedService, UUID> {

  String OF_OWNER =
      """
      select s from OfferedService s where s.id = :id and exists (
        select 1 from Property p where p.id = s.propertyId and p.ownerId = :ownerId)
      """;

  @Query(OF_OWNER)
  Optional<OfferedService> findForOwner(UUID id, UUID ownerId);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query(OF_OWNER)
  Optional<OfferedService> lock(UUID id, UUID ownerId);

  /** In the order they were added. The ones out of use come last. */
  Page<OfferedService> findByPropertyIdOrderByActiveDescCreatedAtAscIdAsc(
      UUID propertyId, Pageable page);
}
