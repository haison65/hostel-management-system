package vn.qlpt.audit;

import java.time.Clock;
import java.util.Map;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.qlpt.shared.web.TraceIdFilter;

/** Who changed what, and when (FR-AUD-01). */
@Service
public class AuditService {

  private final AuditLogRepository lines;
  private final Clock clock;

  AuditService(AuditLogRepository lines, Clock clock) {
    this.lines = lines;
    this.clock = clock;
  }

  /**
   * Writes one line inside the transaction of the change, so that both are saved or neither. The
   * data must not contain passwords, secrets or id numbers.
   *
   * @param before null if the thing is new
   * @param after null if the thing is gone
   */
  @Transactional(propagation = Propagation.MANDATORY)
  public void changedByOwner(
      UUID ownerId,
      AuditedEntity entity,
      UUID entityId,
      AuditAction action,
      Map<String, Object> before,
      Map<String, Object> after) {
    lines.save(
        new AuditLog(
            ownerId,
            entity,
            entityId,
            action,
            before,
            after,
            MDC.get(TraceIdFilter.TRACE_ID),
            clock.instant()));
  }
}
