package vn.qlpt.contract;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** What an owner keeps about a person who rents. P2 adds the remaining columns. */
@Entity
@Table(name = "tenants")
class Tenant {

  @Id private UUID id;
  private UUID ownerId;
  private UUID userId;
  private String fullName;
  private String email;
  private Instant updatedAt;

  protected Tenant() {}

  void linkAccount(UUID userId, Instant now) {
    this.userId = userId;
    this.updatedAt = now;
  }

  UUID getId() {
    return id;
  }

  String getFullName() {
    return fullName;
  }

  String getEmail() {
    return email;
  }
}
