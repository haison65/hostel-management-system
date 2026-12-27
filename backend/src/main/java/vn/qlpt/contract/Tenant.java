package vn.qlpt.contract;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** What an owner keeps about a person who rents (FR-CONT-01). */
@Entity
@Table(name = "tenants")
class Tenant {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  private UUID ownerId;
  private UUID userId;
  private String fullName;
  private String phone;
  private String email;
  private byte[] idNumberEnc;
  private String idNumberLast4;
  private Instant consentAt;
  private Instant createdAt;
  private Instant updatedAt;

  protected Tenant() {}

  Tenant(UUID ownerId, String fullName, String phone, String email, Instant now) {
    this.ownerId = ownerId;
    this.fullName = fullName;
    this.phone = phone;
    this.email = email;
    this.createdAt = now;
    this.updatedAt = now;
  }

  void rename(String fullName) {
    this.fullName = fullName;
  }

  void setPhone(String phone) {
    this.phone = phone;
  }

  void setEmail(String email) {
    this.email = email;
  }

  /** The first time counts: agreeing again does not move it. */
  void setConsent(boolean given, Instant now) {
    if (!given) {
      consentAt = null;
    } else if (consentAt == null) {
      consentAt = now;
    }
  }

  void setIdNumber(byte[] encrypted, String last4) {
    this.idNumberEnc = encrypted;
    this.idNumberLast4 = last4;
  }

  void linkAccount(UUID userId, Instant now) {
    this.userId = userId;
    this.updatedAt = now;
  }

  void touch(Instant now) {
    this.updatedAt = now;
  }

  UUID getId() {
    return id;
  }

  String getFullName() {
    return fullName;
  }

  String getPhone() {
    return phone;
  }

  String getEmail() {
    return email;
  }

  String getIdNumberLast4() {
    return idNumberLast4;
  }

  Instant getConsentAt() {
    return consentAt;
  }

  boolean hasAccount() {
    return userId != null;
  }
}
