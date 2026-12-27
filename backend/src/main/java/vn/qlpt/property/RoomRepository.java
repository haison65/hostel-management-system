package vn.qlpt.property;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

interface RoomRepository extends JpaRepository<Room, UUID> {

  Page<Room> findByPropertyIdOrderByCode(UUID propertyId, Pageable page);

  @Query("select r.id from Room r where r.propertyId = :propertyId")
  List<UUID> findIdsByPropertyId(UUID propertyId);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query(
      """
      select r from Room r where r.id = :id and exists (
        select 1 from Property p where p.id = r.propertyId and p.ownerId = :ownerId)
      """)
  Optional<Room> lock(UUID id, UUID ownerId);
}
