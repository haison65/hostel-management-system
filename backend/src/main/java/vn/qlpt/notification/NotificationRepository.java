package vn.qlpt.notification;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.repository.Repository;

interface NotificationRepository extends Repository<Notification, UUID> {

  void save(Notification notification);

  Optional<Notification> findByDedupeKey(String dedupeKey);
}
