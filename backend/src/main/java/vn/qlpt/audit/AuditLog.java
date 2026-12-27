package vn.qlpt.audit;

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
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Immutable // or Hibernate compares the JSON columns again and may send an UPDATE
@Table(name = "audit_logs")
class AuditLog {

  enum ActorType {
    USER
  }

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  private UUID ownerId;

  @Enumerated(EnumType.STRING)
  private ActorType actorType;

  private UUID actorId;

  @Enumerated(EnumType.STRING)
  private AuditedEntity entityType;

  private UUID entityId;

  @Enumerated(EnumType.STRING)
  private AuditAction action;

  @JdbcTypeCode(SqlTypes.JSON)
  private Map<String, Object> beforeData;

  @JdbcTypeCode(SqlTypes.JSON)
  private Map<String, Object> afterData;

  private String traceId;
  private Instant createdAt;

  protected AuditLog() {}

  AuditLog(
      UUID ownerId,
      AuditedEntity entityType,
      UUID entityId,
      AuditAction action,
      Map<String, Object> beforeData,
      Map<String, Object> afterData,
      String traceId,
      Instant now) {
    this.ownerId = ownerId;
    this.actorType = ActorType.USER;
    this.actorId = ownerId;
    this.entityType = entityType;
    this.entityId = entityId;
    this.action = action;
    this.beforeData = beforeData;
    this.afterData = afterData;
    this.traceId = traceId;
    this.createdAt = now;
  }
}
