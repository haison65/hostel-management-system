package vn.qlpt.audit;

/** What a line of the audit log is about. */
public enum AuditedEntity {
  /** Also for its prices, because a deleted price has no page that could show its history. */
  SERVICE,
  BANK_ACCOUNT
}
