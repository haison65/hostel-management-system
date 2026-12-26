package vn.qlpt.notification;

import java.time.Clock;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationService {

  private final NotificationRepository notifications;
  private final Clock clock;

  NotificationService(NotificationRepository notifications, Clock clock) {
    this.notifications = notifications;
    this.clock = clock;
  }

  /**
   * Queues an email inside the transaction of the caller, so that both are saved or neither. The
   * payload must not contain secrets: the table is part of every backup.
   */
  @Transactional(propagation = Propagation.MANDATORY)
  public void enqueue(
      NotificationKind kind, String dedupeKey, String recipient, Map<String, Object> payload) {
    notifications.save(new Notification(dedupeKey, kind, recipient, payload, clock.instant()));
  }

  @Transactional(readOnly = true)
  public Optional<String> recipientOf(String dedupeKey) {
    return notifications.findByDedupeKey(dedupeKey).map(Notification::getRecipientEmail);
  }
}
