package vn.qlpt.billing;

import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/** What other modules may ask about prices on invoices. P5 brings the invoices themselves. */
@Service
public class PriceUsage {

  private final JdbcClient jdbc;

  PriceUsage(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  /** Every status except DRAFT counts, also VOID: a cancelled invoice still shows its lines. */
  public boolean isOnIssuedInvoice(UUID priceId) {
    return jdbc.sql(
            """
            SELECT EXISTS (SELECT 1 FROM invoice_lines l JOIN invoices i ON i.id = l.invoice_id
                           WHERE l.price_id = :priceId AND i.status <> 'DRAFT')
            """)
        .param("priceId", priceId)
        .query(Boolean.class)
        .single();
  }
}
