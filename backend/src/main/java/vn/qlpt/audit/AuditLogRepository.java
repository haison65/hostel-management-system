package vn.qlpt.audit;

import org.springframework.data.repository.Repository;

/** Lines are only added. The database refuses everything else. */
interface AuditLogRepository extends Repository<AuditLog, Long> {

  void save(AuditLog line);
}
