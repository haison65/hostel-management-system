package vn.qlpt.property;

import jakarta.validation.Valid;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.qlpt.property.PropertyService.NewProperty;
import vn.qlpt.property.PropertyService.PropertyChanges;
import vn.qlpt.shared.time.TimeConfig;
import vn.qlpt.shared.web.CurrentUserId;
import vn.qlpt.shared.web.PageQuery;
import vn.qlpt.shared.web.PageResponse;

@RestController
@RequestMapping("/api/v1/properties")
class PropertyController {

  record PropertyResponse(
      UUID id,
      String name,
      String address,
      int billingDay,
      int dueDays,
      int holdHours,
      UUID bankAccountId,
      OffsetDateTime archivedAt) {
    static PropertyResponse of(Property property) {
      return new PropertyResponse(
          property.getId(),
          property.getName(),
          property.getAddress(),
          property.getBillingDay(),
          property.getDueDays(),
          property.getHoldHours(),
          property.getBankAccountId(),
          TimeConfig.local(property.getArchivedAt()));
    }
  }

  private final PropertyService properties;

  PropertyController(PropertyService properties) {
    this.properties = properties;
  }

  @GetMapping
  PageResponse<PropertyResponse> list(@CurrentUserId UUID ownerId, @Valid PageQuery page) {
    return PageResponse.of(properties.list(ownerId, page.pageable()), PropertyResponse::of);
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  PropertyResponse create(@CurrentUserId UUID ownerId, @Valid @RequestBody NewProperty body) {
    return PropertyResponse.of(properties.create(ownerId, body));
  }

  @GetMapping("/{id}")
  PropertyResponse get(@CurrentUserId UUID ownerId, @PathVariable UUID id) {
    return PropertyResponse.of(properties.get(ownerId, id));
  }

  @PatchMapping("/{id}")
  PropertyResponse change(
      @CurrentUserId UUID ownerId,
      @PathVariable UUID id,
      @Valid @RequestBody PropertyChanges body) {
    return PropertyResponse.of(properties.change(ownerId, id, body));
  }

  @PostMapping("/{id}/archive")
  PropertyResponse archive(@CurrentUserId UUID ownerId, @PathVariable UUID id) {
    return PropertyResponse.of(properties.archive(ownerId, id));
  }
}
