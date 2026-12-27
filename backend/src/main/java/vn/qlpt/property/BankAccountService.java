package vn.qlpt.property;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.qlpt.audit.AuditAction;
import vn.qlpt.audit.AuditService;
import vn.qlpt.audit.AuditedEntity;
import vn.qlpt.property.Banks.Bank;
import vn.qlpt.shared.crypto.Encryption;
import vn.qlpt.shared.error.Constraints;
import vn.qlpt.shared.error.InvalidFieldException;
import vn.qlpt.shared.web.NullOrNotBlank;
import vn.qlpt.shared.web.Texts;

/** FR-PROP-05 */
@Service
class BankAccountService {

  /** The rule of the schema: what fits into a VietQR code. */
  private static final String ACCOUNT_NUMBER = "[A-Za-z0-9]{1,19}";

  private static final String ACCOUNT_NUMBER_MESSAGE =
      "Chỉ gồm chữ không dấu và số, tối đa 19 ký tự";

  record NewBankAccount(
      @NotNull String bankBin,
      @NotNull @Pattern(regexp = ACCOUNT_NUMBER, message = ACCOUNT_NUMBER_MESSAGE)
          String accountNumber,
      @NotBlank String accountHolder) {
    NewBankAccount {
      accountNumber = Texts.strip(accountNumber);
      accountHolder = Texts.strip(accountHolder);
    }
  }

  /** Null keeps the value. */
  record BankAccountChanges(
      String bankBin,
      @Pattern(regexp = ACCOUNT_NUMBER, message = ACCOUNT_NUMBER_MESSAGE) String accountNumber,
      @NullOrNotBlank String accountHolder,
      Boolean active) {
    BankAccountChanges {
      accountNumber = Texts.strip(accountNumber);
      accountHolder = Texts.strip(accountHolder);
    }
  }

  /** The only moment at which the secret can be read. */
  record NewSecret(BankAccount account, String secret) {}

  private final BankAccountRepository accounts;
  private final Banks banks;
  private final Encryption encryption;
  private final AuditService audit;
  private final Clock clock;
  private final SecureRandom random = new SecureRandom();

  BankAccountService(
      BankAccountRepository accounts,
      Banks banks,
      Encryption encryption,
      AuditService audit,
      Clock clock) {
    this.accounts = accounts;
    this.banks = banks;
    this.encryption = encryption;
    this.audit = audit;
    this.clock = clock;
  }

  @Transactional(readOnly = true)
  Page<BankAccount> list(UUID ownerId, Pageable page) {
    return accounts.findByOwnerIdOrderByActiveDescCreatedAtAscIdAsc(ownerId, page);
  }

  @Transactional
  NewSecret create(UUID ownerId, NewBankAccount input) {
    Instant now = clock.instant();
    BankAccount account =
        new BankAccount(
            ownerId, bank(input.bankBin()), input.accountNumber(), input.accountHolder(), now);
    String secret = newSecret(account, now);
    uniqueNumber(() -> accounts.saveAndFlush(account));
    return new NewSecret(account, secret);
  }

  @Transactional
  BankAccount change(UUID ownerId, UUID id, BankAccountChanges changes) {
    BankAccount account = lock(ownerId, id);
    account.change(
        changes.bankBin() == null ? null : bank(changes.bankBin()),
        changes.accountNumber(),
        changes.accountHolder(),
        changes.active(),
        clock.instant());
    uniqueNumber(accounts::flush);
    return account;
  }

  /** From now on webhooks signed with the old secret are refused. */
  @Transactional
  NewSecret rotateSecret(UUID ownerId, UUID id) {
    BankAccount account = lock(ownerId, id);
    String secret = newSecret(account, clock.instant());
    audit.changedByOwner(
        ownerId, AuditedEntity.BANK_ACCOUNT, id, AuditAction.WEBHOOK_SECRET_ROTATED, null, null);
    return new NewSecret(account, secret);
  }

  private String newSecret(BankAccount account, Instant now) {
    byte[] bytes = new byte[32];
    random.nextBytes(bytes);
    String secret = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    account.setSecret(encryption.encrypt(secret), now);
    return secret;
  }

  private BankAccount lock(UUID ownerId, UUID id) {
    return accounts.lock(id, ownerId).orElseThrow(PropertyService::none);
  }

  private Bank bank(String bin) {
    return banks
        .find(bin)
        .orElseThrow(() -> new InvalidFieldException("bankBin", "Hãy chọn một ngân hàng"));
  }

  private static void uniqueNumber(Runnable write) {
    Constraints.unique(
        "bank_accounts_owner_id_bank_bin_account_number_key",
        write,
        () -> new InvalidFieldException("accountNumber", "Bạn đã thêm tài khoản này rồi"));
  }
}
