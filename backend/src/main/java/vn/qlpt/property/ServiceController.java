package vn.qlpt.property;

import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.qlpt.property.PriceHistory.NewPrice;
import vn.qlpt.property.PriceHistory.PriceChanges;
import vn.qlpt.property.PriceHistory.PriceOfService;
import vn.qlpt.property.ServiceCatalog.NewService;
import vn.qlpt.property.ServiceCatalog.ServiceChanges;
import vn.qlpt.property.ServiceCatalog.ServiceWithPrice;
import vn.qlpt.shared.web.CurrentUserId;
import vn.qlpt.shared.web.PageQuery;
import vn.qlpt.shared.web.PageResponse;

/** Services and their prices. */
@RestController
@RequestMapping("/api/v1")
class ServiceController {

  /**
   * @param warning a text to show next to the price, or null (BR-24)
   */
  record PriceResponse(
      UUID id,
      LocalDate effectiveFrom,
      PriceModel model,
      BigDecimal unitPrice,
      List<PriceTier> tiers,
      String warning) {}

  record ServiceResponse(
      UUID id,
      String name,
      ServiceKind kind,
      Utility utility,
      String unit,
      boolean active,
      PriceResponse currentPrice) {}

  private final ServiceCatalog services;
  private final PriceHistory prices;
  private final ElectricityPriceWarning warning;

  ServiceController(ServiceCatalog services, PriceHistory prices, ElectricityPriceWarning warning) {
    this.services = services;
    this.prices = prices;
    this.warning = warning;
  }

  @GetMapping("/properties/{id}/services")
  PageResponse<ServiceResponse> list(
      @CurrentUserId UUID ownerId, @PathVariable UUID id, @Valid PageQuery page) {
    return PageResponse.of(services.list(ownerId, id, page.pageable()), this::response);
  }

  @PostMapping("/properties/{id}/services")
  @ResponseStatus(HttpStatus.CREATED)
  ServiceResponse create(
      @CurrentUserId UUID ownerId, @PathVariable UUID id, @Valid @RequestBody NewService body) {
    return response(services.create(ownerId, id, body));
  }

  @PatchMapping("/services/{id}")
  ServiceResponse change(
      @CurrentUserId UUID ownerId, @PathVariable UUID id, @Valid @RequestBody ServiceChanges body) {
    return response(services.change(ownerId, id, body));
  }

  @GetMapping("/services/{id}/prices")
  PageResponse<PriceResponse> prices(
      @CurrentUserId UUID ownerId, @PathVariable UUID id, @Valid PageQuery page) {
    return PageResponse.of(prices.list(ownerId, id, page.pageable()), this::response);
  }

  @PostMapping("/services/{id}/prices")
  @ResponseStatus(HttpStatus.CREATED)
  PriceResponse addPrice(
      @CurrentUserId UUID ownerId, @PathVariable UUID id, @Valid @RequestBody NewPrice body) {
    return response(prices.add(ownerId, id, body));
  }

  @PatchMapping("/prices/{id}")
  PriceResponse changePrice(
      @CurrentUserId UUID ownerId, @PathVariable UUID id, @Valid @RequestBody PriceChanges body) {
    return response(prices.change(ownerId, id, body));
  }

  @DeleteMapping("/prices/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  void deletePrice(@CurrentUserId UUID ownerId, @PathVariable UUID id) {
    prices.delete(ownerId, id);
  }

  private ServiceResponse response(ServiceWithPrice view) {
    OfferedService service = view.service();
    return new ServiceResponse(
        service.getId(),
        service.getName(),
        service.getKind(),
        service.getUtility(),
        service.getUnit(),
        service.isActive(),
        view.currentPrice() == null
            ? null
            : response(new PriceOfService(view.currentPrice(), service)));
  }

  private PriceResponse response(PriceOfService view) {
    PriceTerms terms = view.price().getTerms();
    return new PriceResponse(
        view.price().getId(),
        terms.effectiveFrom(),
        terms.model(),
        terms.unitPrice(),
        terms.tiers(),
        warning.of(view.service(), terms));
  }
}
