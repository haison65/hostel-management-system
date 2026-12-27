package vn.qlpt.property;

import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

interface ServicePriceRepository extends JpaRepository<ServicePrice, UUID> {

  Page<ServicePrice> findByServiceIdOrderByEffectiveFromDesc(UUID serviceId, Pageable page);

  /** BR-06, for many services at once. A service without a price on that day is missing. */
  @Query(
      """
      select p from ServicePrice p where p.serviceId in :serviceIds and p.effectiveFrom = (
        select max(q.effectiveFrom) from ServicePrice q
        where q.serviceId = p.serviceId and q.effectiveFrom <= :day)
      """)
  List<ServicePrice> findEffectiveOn(LocalDate day, Collection<UUID> serviceIds);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query(
      """
      select sp from ServicePrice sp where sp.id = :id and exists (
        select 1 from OfferedService s, Property p
        where s.id = sp.serviceId and p.id = s.propertyId and p.ownerId = :ownerId)
      """)
  Optional<ServicePrice> lock(UUID id, UUID ownerId);
}
