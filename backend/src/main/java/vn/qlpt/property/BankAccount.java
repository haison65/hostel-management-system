package vn.qlpt.property;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import vn.qlpt.property.Banks.Bank;

/** Where the tenants send their money. */
@Entity
@Table(name = "bank_accounts")
class BankAccount {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  private UUID ownerId;
  private String bankBin;
  private String bankName;
  private String accountNumber;
  private String accountHolder;
  private byte[] webhookSecretEnc;
  private boolean active = true;
  private Instant lastWebhookAt;
  private Instant createdAt;
  private Instant updatedAt;

  protected BankAccount() {}

  BankAccount(UUID ownerId, Bank bank, String accountNumber, String accountHolder, Instant now) {
    this.ownerId = ownerId;
    this.accountNumber = accountNumber;
    this.accountHolder = accountHolder;
    this.createdAt = now;
    this.updatedAt = now;
    setBank(bank);
  }

  void change(Bank bank, String accountNumber, String accountHolder, Boolean active, Instant now) {
    if (bank != null) setBank(bank);
    if (accountNumber != null) this.accountNumber = accountNumber;
    if (accountHolder != null) this.accountHolder = accountHolder;
    if (active != null) this.active = active;
    updatedAt = now;
  }

  private void setBank(Bank bank) {
    this.bankBin = bank.bin();
    this.bankName = bank.shortName();
  }

  void setSecret(byte[] encrypted, Instant now) {
    this.webhookSecretEnc = encrypted;
    this.updatedAt = now;
  }

  UUID getId() {
    return id;
  }

  String getBankBin() {
    return bankBin;
  }

  String getBankName() {
    return bankName;
  }

  String getAccountNumber() {
    return accountNumber;
  }

  String getAccountHolder() {
    return accountHolder;
  }

  boolean isActive() {
    return active;
  }

  Instant getLastWebhookAt() {
    return lastWebhookAt;
  }
}
