package vn.qlpt.notification;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** An email waiting to be sent. P8 adds the columns that track the sending. */
@Entity
@Table(name = "notifications")
class Notification {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  private String dedupeKey;

  @Enumerated(EnumType.STRING)
  private NotificationKind kind;

  private String recipientEmail;

  @JdbcTypeCode(SqlTypes.JSON)
  private Map<String, Object> payload;

  private Instant nextAttemptAt;
  private Instant createdAt;

  protected Notification() {}

  Notification(
      String dedupeKey,
      NotificationKind kind,
      String recipientEmail,
      Map<String, Object> payload,
      Instant now) {
    this.dedupeKey = dedupeKey;
    this.kind = kind;
    this.recipientEmail = recipientEmail;
    this.payload = payload;
    this.nextAttemptAt = now;
    this.createdAt = now;
  }

  String getRecipientEmail() {
    return recipientEmail;
  }
}
