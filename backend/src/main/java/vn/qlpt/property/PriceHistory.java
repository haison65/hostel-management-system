package vn.qlpt.property;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.qlpt.audit.AuditAction;
import vn.qlpt.audit.AuditService;
import vn.qlpt.audit.AuditedEntity;
import vn.qlpt.billing.PriceUsage;
import vn.qlpt.shared.error.AppException;
import vn.qlpt.shared.error.Constraints;
import vn.qlpt.shared.error.ErrorCode;
import vn.qlpt.shared.error.InvalidFieldException;

/** The prices of a service over time (FR-PROP-03, FR-PROP-04). */
@Service
class PriceHistory {

  record NewPrice(
      @NotNull LocalDate effectiveFrom,
      @NotNull PriceModel model,
      @PositiveOrZero @Digits(integer = 10, fraction = 2) BigDecimal unitPrice,
      List<@NotNull @Valid PriceTier> tiers) {
    PriceTerms terms() {
      return new PriceTerms(effectiveFrom, model, unitPrice, tiers);
    }
  }

  /** Null keeps the value, as far as it fits the model. */
  record PriceChanges(
      LocalDate effectiveFrom,
      PriceModel model,
      @PositiveOrZero @Digits(integer = 10, fraction = 2) BigDecimal unitPrice,
      List<@NotNull @Valid PriceTier> tiers) {
    PriceTerms applyTo(PriceTerms old) {
      PriceModel newModel = model == null ? old.model() : model;
      return new PriceTerms(
          effectiveFrom == null ? old.effectiveFrom() : effectiveFrom,
          newModel,
          unitPrice == null && newModel == PriceModel.FLAT ? old.unitPrice() : unitPrice,
          tiers == null && newModel == PriceModel.TIERED ? old.tiers() : tiers);
    }
  }

  record PriceOfService(ServicePrice price, OfferedService service) {}

  private final ServicePriceRepository prices;
  private final OfferedServiceRepository services;
  private final PriceUsage usage;
  private final AuditService audit;
  private final Clock clock;

  PriceHistory(
      ServicePriceRepository prices,
      OfferedServiceRepository services,
      PriceUsage usage,
      AuditService audit,
      Clock clock) {
    this.prices = prices;
    this.services = services;
    this.usage = usage;
    this.audit = audit;
    this.clock = clock;
  }

  @Transactional(readOnly = true)
  Page<PriceOfService> list(UUID ownerId, UUID serviceId, Pageable page) {
    OfferedService service =
        services.findForOwner(serviceId, ownerId).orElseThrow(PropertyService::none);
    return prices
        .findByServiceIdOrderByEffectiveFromDesc(serviceId, page)
        .map(price -> new PriceOfService(price, service));
  }

  @Transactional
  PriceOfService add(UUID ownerId, UUID serviceId, NewPrice input) {
    OfferedService service =
        services.findForOwner(serviceId, ownerId).orElseThrow(PropertyService::none);
    PriceTerms terms = input.terms();
    terms.check("", service);
    ServicePrice price = new ServicePrice(serviceId, terms, ownerId, clock.instant());
    uniqueDay(() -> prices.saveAndFlush(price));
    audit.changedByOwner(
        ownerId, AuditedEntity.SERVICE, serviceId, AuditAction.PRICE_ADDED, null, terms.forAudit());
    return new PriceOfService(price, service);
  }

  @Transactional
  PriceOfService change(UUID ownerId, UUID id, PriceChanges changes) {
    ServicePrice price = lockUnused(ownerId, id);
    OfferedService service = services.findById(price.getServiceId()).orElseThrow();
    PriceTerms before = price.getTerms();
    PriceTerms after = changes.applyTo(before);
    after.check("", service);
    price.setTerms(after);
    uniqueDay(prices::flush);
    audit.changedByOwner(
        ownerId,
        AuditedEntity.SERVICE,
        price.getServiceId(),
        AuditAction.PRICE_CHANGED,
        before.forAudit(),
        after.forAudit());
    return new PriceOfService(price, service);
  }

  @Transactional
  void delete(UUID ownerId, UUID id) {
    ServicePrice price = lockUnused(ownerId, id);
    prices.delete(price);
    audit.changedByOwner(
        ownerId,
        AuditedEntity.SERVICE,
        price.getServiceId(),
        AuditAction.PRICE_DELETED,
        price.getTerms().forAudit(),
        null);
  }

  private ServicePrice lockUnused(UUID ownerId, UUID id) {
    ServicePrice price = prices.lock(id, ownerId).orElseThrow(PropertyService::none);
    if (usage.isOnIssuedInvoice(id)) {
      throw new AppException(
          ErrorCode.PRICE_IN_USE, "Muốn đổi giá, hãy thêm giá mới với ngày hiệu lực mới");
    }
    return price;
  }

  private static void uniqueDay(Runnable write) {
    Constraints.unique(
        "service_prices_service_id_effective_from_key",
        write,
        () -> new InvalidFieldException("effectiveFrom", "Ngày này đã có một giá khác"));
  }
}
