package vn.qlpt.property;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.Valid;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.qlpt.property.BankAccountService.BankAccountChanges;
import vn.qlpt.property.BankAccountService.NewBankAccount;
import vn.qlpt.property.BankAccountService.NewSecret;
import vn.qlpt.property.Banks.Bank;
import vn.qlpt.shared.time.TimeConfig;
import vn.qlpt.shared.web.CurrentUserId;
import vn.qlpt.shared.web.PageQuery;
import vn.qlpt.shared.web.PageResponse;

@RestController
@RequestMapping("/api/v1")
class BankAccountController {

  /**
   * @param webhookSecret only in the answer that creates it
   */
  record BankAccountResponse(
      UUID id,
      String bankBin,
      String bankName,
      String accountNumber,
      String accountHolder,
      boolean active,
      OffsetDateTime lastWebhookAt,
      String webhookUrl,
      @JsonInclude(JsonInclude.Include.NON_NULL) String webhookSecret) {}

  private final BankAccountService accounts;
  private final Banks banks;
  private final String webhookBase;

  BankAccountController(
      BankAccountService accounts, Banks banks, @Value("${app.public-url}") String publicUrl) {
    this.accounts = accounts;
    this.banks = banks;
    this.webhookBase = publicUrl.replaceAll("/+$", "") + "/api/v1/webhooks/sepay/";
  }

  @GetMapping("/banks")
  PageResponse<Bank> banks(@Valid PageQuery query) {
    Pageable page = query.pageable();
    List<Bank> all = banks.all();
    List<Bank> items = all.stream().skip(page.getOffset()).limit(page.getPageSize()).toList();
    return PageResponse.of(new PageImpl<>(items, page, all.size()), bank -> bank);
  }

  @GetMapping("/bank-accounts")
  PageResponse<BankAccountResponse> list(@CurrentUserId UUID ownerId, @Valid PageQuery page) {
    return PageResponse.of(
        accounts.list(ownerId, page.pageable()), account -> response(account, null));
  }

  @PostMapping("/bank-accounts")
  @ResponseStatus(HttpStatus.CREATED)
  BankAccountResponse create(@CurrentUserId UUID ownerId, @Valid @RequestBody NewBankAccount body) {
    return response(accounts.create(ownerId, body));
  }

  @PatchMapping("/bank-accounts/{id}")
  BankAccountResponse change(
      @CurrentUserId UUID ownerId,
      @PathVariable UUID id,
      @Valid @RequestBody BankAccountChanges body) {
    return response(accounts.change(ownerId, id, body), null);
  }

  @PostMapping("/bank-accounts/{id}/rotate-secret")
  BankAccountResponse rotateSecret(@CurrentUserId UUID ownerId, @PathVariable UUID id) {
    return response(accounts.rotateSecret(ownerId, id));
  }

  private BankAccountResponse response(NewSecret created) {
    return response(created.account(), created.secret());
  }

  private BankAccountResponse response(BankAccount account, String secret) {
    return new BankAccountResponse(
        account.getId(),
        account.getBankBin(),
        account.getBankName(),
        account.getAccountNumber(),
        account.getAccountHolder(),
        account.isActive(),
        TimeConfig.local(account.getLastWebhookAt()),
        webhookBase + account.getId(),
        secret);
  }
}
