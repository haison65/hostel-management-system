package vn.qlpt.property;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.qlpt.property.PriceHistory.NewPrice;
import vn.qlpt.shared.error.Constraints;
import vn.qlpt.shared.error.InvalidFieldException;
import vn.qlpt.shared.web.NullOrNotBlank;
import vn.qlpt.shared.web.Texts;

/** The services of a property (FR-PROP-03). */
@Service
class ServiceCatalog {

  record NewService(
      @NotBlank String name,
      @NotNull ServiceKind kind,
      Utility utility,
      @NotBlank String unit,
      @NotNull @Valid NewPrice price) {
    NewService {
      name = Texts.strip(name);
      unit = Texts.strip(unit);
    }
  }

  /** Null keeps the value. The kind stays, because contracts and readings depend on it. */
  record ServiceChanges(@NullOrNotBlank String name, Boolean active) {
    ServiceChanges {
      name = Texts.strip(name);
    }
  }

  /**
   * @param currentPrice null if the first price starts in the future
   */
  record ServiceWithPrice(OfferedService service, ServicePrice currentPrice) {}

  private final OfferedServiceRepository services;
  private final ServicePriceRepository prices;
  private final PropertyRepository properties;
  private final Clock clock;

  ServiceCatalog(
      OfferedServiceRepository services,
      ServicePriceRepository prices,
      PropertyRepository properties,
      Clock clock) {
    this.services = services;
    this.prices = prices;
    this.properties = properties;
    this.clock = clock;
  }

  @Transactional(readOnly = true)
  Page<ServiceWithPrice> list(UUID ownerId, UUID propertyId, Pageable page) {
    checkOwner(ownerId, propertyId);
    Page<OfferedService> found =
        services.findByPropertyIdOrderByActiveDescCreatedAtAscIdAsc(propertyId, page);
    Map<UUID, ServicePrice> current = currentPrices(found.map(OfferedService::getId).getContent());
    return found.map(service -> new ServiceWithPrice(service, current.get(service.getId())));
  }

  @Transactional
  ServiceWithPrice create(UUID ownerId, UUID propertyId, NewService input) {
    checkOwner(ownerId, propertyId);
    OfferedService service = new OfferedService(propertyId, input, clock.instant());
    if (service.isElectricity() && service.getKind() != ServiceKind.METERED) {
      throw new InvalidFieldException("kind", "Điện luôn tính theo đồng hồ");
    }
    PriceTerms terms = input.price().terms();
    terms.check("price.", service);
    uniqueName(() -> services.saveAndFlush(service));
    prices.saveAndFlush(new ServicePrice(service.getId(), terms, ownerId, clock.instant()));
    return withPrice(service);
  }

  @Transactional
  ServiceWithPrice change(UUID ownerId, UUID id, ServiceChanges changes) {
    OfferedService service = services.lock(id, ownerId).orElseThrow(PropertyService::none);
    service.change(changes);
    uniqueName(services::flush);
    return withPrice(service);
  }

  private ServiceWithPrice withPrice(OfferedService service) {
    return new ServiceWithPrice(
        service, currentPrices(List.of(service.getId())).get(service.getId()));
  }

  private Map<UUID, ServicePrice> currentPrices(List<UUID> serviceIds) {
    return prices.findEffectiveOn(LocalDate.now(clock), serviceIds).stream()
        .collect(Collectors.toMap(ServicePrice::getServiceId, Function.identity()));
  }

  private static void uniqueName(Runnable write) {
    Constraints.unique(
        "services_property_id_name_key",
        write,
        () -> new InvalidFieldException("name", "Nhà trọ này đã có dịch vụ cùng tên"));
  }

  private void checkOwner(UUID ownerId, UUID propertyId) {
    if (!properties.existsByIdAndOwnerId(propertyId, ownerId)) {
      throw PropertyService.none();
    }
  }
}
