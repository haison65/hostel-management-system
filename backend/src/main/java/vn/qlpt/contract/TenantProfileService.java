package vn.qlpt.contract;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.qlpt.shared.crypto.Encryption;
import vn.qlpt.shared.error.AppException;
import vn.qlpt.shared.error.ErrorCode;
import vn.qlpt.shared.web.NullOrNotBlank;
import vn.qlpt.shared.web.Texts;

/** FR-CONT-01 */
@Service
class TenantProfileService {

  private static final String PHONE = "[0-9+ .()-]{8,20}";
  private static final String PHONE_MESSAGE = "Số điện thoại không đúng định dạng";

  /**
   * Citizen cards have 12 digits, the old ones 9, passports a letter and 7 or 8 digits. The schema
   * keeps the last four characters as digits.
   */
  private static final String ID_NUMBER = "[A-Z0-9]{4,16}[0-9]{4}";

  private static final String ID_NUMBER_MESSAGE = "Gồm 8 đến 20 chữ và số, bốn ký tự cuối là số";

  /**
   * @param consent the person agreed that their data is kept
   */
  record NewTenant(
      @NotBlank String fullName,
      @Pattern(regexp = PHONE, message = PHONE_MESSAGE) String phone,
      @Email String email,
      @Pattern(regexp = ID_NUMBER, message = ID_NUMBER_MESSAGE) String idNumber,
      Boolean consent) {
    NewTenant {
      fullName = Texts.strip(fullName);
      phone = Texts.emptyToNull(phone);
      email = Texts.emptyToNull(email);
      idNumber = Texts.emptyToNull(withoutSpaces(idNumber));
      consent = consent != null && consent;
    }
  }

  /** Null keeps the value. An empty Optional removes it. */
  record TenantChanges(
      @NullOrNotBlank String fullName,
      Optional<@Pattern(regexp = PHONE, message = PHONE_MESSAGE) String> phone,
      Optional<@Email String> email,
      Optional<@Pattern(regexp = ID_NUMBER, message = ID_NUMBER_MESSAGE) String> idNumber,
      Boolean consent) {
    TenantChanges {
      fullName = Texts.strip(fullName);
      phone = Texts.emptyToRemoved(phone);
      email = Texts.emptyToRemoved(email);
      idNumber =
          idNumber == null
              ? null
              : Texts.emptyToRemoved(idNumber.map(TenantProfileService::withoutSpaces));
    }
  }

  private final TenantRepository tenants;
  private final Encryption encryption;
  private final Clock clock;

  TenantProfileService(TenantRepository tenants, Encryption encryption, Clock clock) {
    this.tenants = tenants;
    this.encryption = encryption;
    this.clock = clock;
  }

  @Transactional(readOnly = true)
  Page<Tenant> list(UUID ownerId, Pageable page) {
    return tenants.findByOwnerIdOrderByFullNameAscIdAsc(ownerId, page);
  }

  @Transactional(readOnly = true)
  Tenant get(UUID ownerId, UUID id) {
    return tenants.findByIdAndOwnerId(id, ownerId).orElseThrow(TenantProfileService::none);
  }

  @Transactional
  Tenant create(UUID ownerId, NewTenant input) {
    Instant now = clock.instant();
    Tenant tenant = new Tenant(ownerId, input.fullName(), input.phone(), input.email(), now);
    tenant.setConsent(input.consent(), now);
    if (input.idNumber() != null) {
      setIdNumber(tenant, input.idNumber());
    }
    checkConsent(tenant);
    return tenants.save(tenant);
  }

  @Transactional
  Tenant change(UUID ownerId, UUID id, TenantChanges changes) {
    Instant now = clock.instant();
    Tenant tenant = tenants.lock(id, ownerId).orElseThrow(TenantProfileService::none);
    if (changes.fullName() != null) tenant.rename(changes.fullName());
    if (changes.phone() != null) tenant.setPhone(changes.phone().orElse(null));
    if (changes.email() != null) tenant.setEmail(changes.email().orElse(null));
    if (changes.consent() != null) tenant.setConsent(changes.consent(), now);
    if (changes.idNumber() != null) setIdNumber(tenant, changes.idNumber().orElse(null));
    checkConsent(tenant);
    tenant.touch(now);
    return tenant;
  }

  private void setIdNumber(Tenant tenant, String number) {
    if (number == null) {
      tenant.setIdNumber(null, null);
    } else {
      tenant.setIdNumber(encryption.encrypt(number), number.substring(number.length() - 4));
    }
  }

  /**
   * Also when the consent is taken back: the number has to go first, and the owner decides that.
   */
  private static void checkConsent(Tenant tenant) {
    if (tenant.getIdNumberLast4() != null && tenant.getConsentAt() == null) {
      throw new AppException(
          ErrorCode.CONSENT_REQUIRED, "Chỉ lưu số giấy tờ khi người thuê đã đồng ý");
    }
  }

  private static String withoutSpaces(String number) {
    return number == null ? null : number.replaceAll("\\s", "").toUpperCase(Locale.ROOT);
  }

  private static AppException none() {
    return new AppException(ErrorCode.NOT_FOUND);
  }
}
