package vn.qlpt.property;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.qlpt.contract.OpenContracts;
import vn.qlpt.shared.error.AppException;
import vn.qlpt.shared.error.ErrorCode;
import vn.qlpt.shared.error.InvalidFieldException;
import vn.qlpt.shared.web.NullOrNotBlank;
import vn.qlpt.shared.web.Texts;

/** FR-PROP-01 */
@Service
class PropertyService {

  record NewProperty(
      @NotBlank String name,
      @NotBlank String address,
      @Min(1) @Max(28) Short billingDay,
      @Min(1) @Max(30) Short dueDays,
      @Min(1) @Max(720) Short holdHours,
      UUID bankAccountId) {
    NewProperty {
      name = Texts.strip(name);
      address = Texts.strip(address);
      // The defaults of the schema
      billingDay = billingDay == null ? 1 : billingDay;
      dueDays = dueDays == null ? 5 : dueDays;
      holdHours = holdHours == null ? 48 : holdHours;
    }
  }

  /** Null keeps the value. An empty Optional takes the account away. */
  record PropertyChanges(
      @NullOrNotBlank String name,
      @NullOrNotBlank String address,
      @Min(1) @Max(28) Short billingDay,
      @Min(1) @Max(30) Short dueDays,
      @Min(1) @Max(720) Short holdHours,
      Optional<UUID> bankAccountId) {
    PropertyChanges {
      name = Texts.strip(name);
      address = Texts.strip(address);
    }
  }

  private final PropertyRepository properties;
  private final RoomRepository rooms;
  private final BankAccountRepository bankAccounts;
  private final OpenContracts openContracts;
  private final Clock clock;

  PropertyService(
      PropertyRepository properties,
      RoomRepository rooms,
      BankAccountRepository bankAccounts,
      OpenContracts openContracts,
      Clock clock) {
    this.properties = properties;
    this.rooms = rooms;
    this.bankAccounts = bankAccounts;
    this.openContracts = openContracts;
    this.clock = clock;
  }

  @Transactional(readOnly = true)
  Page<Property> list(UUID ownerId, Pageable page) {
    return properties.list(ownerId, page);
  }

  @Transactional(readOnly = true)
  Property get(UUID ownerId, UUID id) {
    return properties.findByIdAndOwnerId(id, ownerId).orElseThrow(PropertyService::none);
  }

  @Transactional
  Property create(UUID ownerId, NewProperty input) {
    checkBankAccount(ownerId, input.bankAccountId());
    return properties.save(new Property(ownerId, input, clock.instant()));
  }

  @Transactional
  Property change(UUID ownerId, UUID id, PropertyChanges changes) {
    Property property = lock(ownerId, id);
    if (changes.bankAccountId() != null) {
      changes
          .bankAccountId()
          .filter(account -> !account.equals(property.getBankAccountId()))
          .ifPresent(account -> checkBankAccount(ownerId, account));
    }
    property.change(changes, clock.instant());
    return property;
  }

  @Transactional
  Property archive(UUID ownerId, UUID id) {
    Property property = lock(ownerId, id);
    if (!openContracts.ofRooms(rooms.findIdsByPropertyId(id)).isEmpty()) {
      throw new AppException(
          ErrorCode.HAS_OPEN_CONTRACT, "Thanh lý hoặc hủy hết hợp đồng của nhà trọ này trước");
    }
    property.archive(clock.instant());
    return property;
  }

  private Property lock(UUID ownerId, UUID id) {
    return properties.lock(id, ownerId).orElseThrow(PropertyService::none);
  }

  private void checkBankAccount(UUID ownerId, UUID accountId) {
    if (accountId == null) {
      return;
    }
    BankAccount account =
        bankAccounts
            .findByIdAndOwnerId(accountId, ownerId)
            .orElseThrow(
                () -> new AppException(ErrorCode.NOT_FOUND, "Không tìm thấy tài khoản ngân hàng"));
    if (!account.isActive()) {
      throw new InvalidFieldException("bankAccountId", "Tài khoản này đã ngừng dùng");
    }
  }

  static AppException none() {
    return new AppException(ErrorCode.NOT_FOUND);
  }
}
