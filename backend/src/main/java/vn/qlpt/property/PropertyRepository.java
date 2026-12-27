package vn.qlpt.property;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

interface PropertyRepository extends Repository<Property, UUID> {

  Property save(Property property);

  Optional<Property> findByIdAndOwnerId(UUID id, UUID ownerId);

  boolean existsByIdAndOwnerId(UUID id, UUID ownerId);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select p from Property p where p.id = :id and p.ownerId = :ownerId")
  Optional<Property> lock(UUID id, UUID ownerId);

  /** The archived ones come last. */
  @Query(
      """
      select p from Property p where p.ownerId = :ownerId
      order by case when p.archivedAt is null then 0 else 1 end, p.name, p.id
      """)
  Page<Property> list(UUID ownerId, Pageable page);
}
