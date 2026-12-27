package vn.qlpt.audit;

/** The changes listed in FR-AUD-01. Each phase adds the ones it brings. */
public enum AuditAction {
  PRICE_ADDED,
  PRICE_CHANGED,
  PRICE_DELETED,
  WEBHOOK_SECRET_ROTATED
}
