package vn.qlpt.property;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import vn.qlpt.property.PropertyService.NewProperty;
import vn.qlpt.property.PropertyService.PropertyChanges;

@Entity
@Table(name = "properties")
class Property {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  private UUID ownerId;
  private String name;
  private String address;
  private short billingDay;
  private short dueDays;
  private short holdHours;
  private UUID bankAccountId;
  private Instant archivedAt;
  private Instant createdAt;
  private Instant updatedAt;

  protected Property() {}

  Property(UUID ownerId, NewProperty input, Instant now) {
    this.ownerId = ownerId;
    this.name = input.name();
    this.address = input.address();
    this.billingDay = input.billingDay();
    this.dueDays = input.dueDays();
    this.holdHours = input.holdHours();
    this.bankAccountId = input.bankAccountId();
    this.createdAt = now;
    this.updatedAt = now;
  }

  void change(PropertyChanges changes, Instant now) {
    if (changes.name() != null) name = changes.name();
    if (changes.address() != null) address = changes.address();
    if (changes.billingDay() != null) billingDay = changes.billingDay();
    if (changes.dueDays() != null) dueDays = changes.dueDays();
    if (changes.holdHours() != null) holdHours = changes.holdHours();
    if (changes.bankAccountId() != null) bankAccountId = changes.bankAccountId().orElse(null);
    updatedAt = now;
  }

  /** Archiving again keeps the first date. */
  void archive(Instant now) {
    if (archivedAt == null) {
      archivedAt = now;
      updatedAt = now;
    }
  }

  UUID getId() {
    return id;
  }

  String getName() {
    return name;
  }

  String getAddress() {
    return address;
  }

  short getBillingDay() {
    return billingDay;
  }

  short getDueDays() {
    return dueDays;
  }

  short getHoldHours() {
    return holdHours;
  }

  UUID getBankAccountId() {
    return bankAccountId;
  }

  Instant getArchivedAt() {
    return archivedAt;
  }
}
