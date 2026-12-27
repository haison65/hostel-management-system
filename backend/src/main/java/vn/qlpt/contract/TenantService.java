package vn.qlpt.contract;

import java.time.Clock;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.qlpt.shared.error.AppException;
import vn.qlpt.shared.error.Constraints;
import vn.qlpt.shared.error.ErrorCode;

/** Profiles for other modules, inside their transaction. */
@Service
@Transactional(propagation = Propagation.MANDATORY)
public class TenantService {

  public record Profile(UUID id, String fullName, String email) {}

  private final TenantRepository tenants;
  private final Clock clock;

  TenantService(TenantRepository tenants, Clock clock) {
    this.tenants = tenants;
    this.clock = clock;
  }

  /** Locks the profile, so that two invitations for one person are handled one after the other. */
  public Profile lockForOwner(UUID tenantId, UUID ownerId) {
    return profile(tenants.lock(tenantId, ownerId).orElseThrow(TenantService::none));
  }

  /** For callers that hold another proof than ownership, such as an invitation. */
  public Profile lock(UUID tenantId) {
    return profile(tenants.lock(tenantId).orElseThrow(TenantService::none));
  }

  public void linkAccount(UUID tenantId, UUID userId) {
    tenants.lock(tenantId).orElseThrow(TenantService::none).linkAccount(userId, clock.instant());
    try {
      tenants.flush();
    } catch (DataIntegrityViolationException ex) {
      if (Constraints.isViolated(ex, "tenants_owner_id_user_id_key")) {
        throw new AppException(
            ErrorCode.EMAIL_TAKEN,
            "Tài khoản này đã được liên kết với một hồ sơ khác của cùng chủ trọ");
      }
      throw ex;
    }
  }

  private static Profile profile(Tenant tenant) {
    return new Profile(tenant.getId(), tenant.getFullName(), tenant.getEmail());
  }

  private static AppException none() {
    return new AppException(ErrorCode.NOT_FOUND);
  }
}
