package vn.qlpt.auth;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "users")
class User {

  enum Status {
    ACTIVE,
    LOCKED
  }

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @Enumerated(EnumType.STRING)
  private Role role;

  private String email;
  private String passwordHash;
  private String fullName;

  @Enumerated(EnumType.STRING)
  private Status status = Status.ACTIVE;

  private Instant createdAt;
  private Instant updatedAt;

  protected User() {}

  User(Role role, String email, String passwordHash, String fullName, Instant now) {
    this.role = role;
    this.email = email;
    this.passwordHash = passwordHash;
    this.fullName = fullName;
    this.createdAt = now;
    this.updatedAt = now;
  }

  void changePassword(String passwordHash, Instant now) {
    this.passwordHash = passwordHash;
    this.updatedAt = now;
  }

  boolean isActive() {
    return status == Status.ACTIVE;
  }

  UUID getId() {
    return id;
  }

  Role getRole() {
    return role;
  }

  String getEmail() {
    return email;
  }

  String getPasswordHash() {
    return passwordHash;
  }

  String getFullName() {
    return fullName;
  }
}
