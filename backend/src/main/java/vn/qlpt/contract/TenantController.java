package vn.qlpt.contract;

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
import vn.qlpt.contract.TenantProfileService.NewTenant;
import vn.qlpt.contract.TenantProfileService.TenantChanges;
import vn.qlpt.shared.time.TimeConfig;
import vn.qlpt.shared.web.CurrentUserId;
import vn.qlpt.shared.web.PageQuery;
import vn.qlpt.shared.web.PageResponse;

@RestController
@RequestMapping("/api/v1/tenants")
class TenantController {

  /** Of the id number only the end leaves the server (FR-CONT-01). */
  record TenantResponse(
      UUID id,
      String fullName,
      String phone,
      String email,
      String idNumberLast4,
      OffsetDateTime consentAt,
      boolean hasAccount) {
    static TenantResponse of(Tenant tenant) {
      return new TenantResponse(
          tenant.getId(),
          tenant.getFullName(),
          tenant.getPhone(),
          tenant.getEmail(),
          tenant.getIdNumberLast4(),
          TimeConfig.local(tenant.getConsentAt()),
          tenant.hasAccount());
    }
  }

  private final TenantProfileService profiles;

  TenantController(TenantProfileService profiles) {
    this.profiles = profiles;
  }

  @GetMapping
  PageResponse<TenantResponse> list(@CurrentUserId UUID ownerId, @Valid PageQuery page) {
    return PageResponse.of(profiles.list(ownerId, page.pageable()), TenantResponse::of);
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  TenantResponse create(@CurrentUserId UUID ownerId, @Valid @RequestBody NewTenant body) {
    return TenantResponse.of(profiles.create(ownerId, body));
  }

  @GetMapping("/{id}")
  TenantResponse get(@CurrentUserId UUID ownerId, @PathVariable UUID id) {
    return TenantResponse.of(profiles.get(ownerId, id));
  }

  @PatchMapping("/{id}")
  TenantResponse change(
      @CurrentUserId UUID ownerId, @PathVariable UUID id, @Valid @RequestBody TenantChanges body) {
    return TenantResponse.of(profiles.change(ownerId, id, body));
  }
}
