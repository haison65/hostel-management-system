package vn.qlpt.property;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** One line of the price history. It counts from its day until the next line starts (BR-06). */
@Entity
@Table(name = "service_prices")
class ServicePrice {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  private UUID serviceId;
  private LocalDate effectiveFrom;

  @Enumerated(EnumType.STRING)
  private PriceModel model;

  private BigDecimal unitPrice;

  @JdbcTypeCode(SqlTypes.JSON)
  private List<PriceTier> tiers;

  private UUID createdBy;
  private Instant createdAt;

  protected ServicePrice() {}

  ServicePrice(UUID serviceId, PriceTerms terms, UUID createdBy, Instant now) {
    this.serviceId = serviceId;
    this.createdBy = createdBy;
    this.createdAt = now;
    setTerms(terms);
  }

  void setTerms(PriceTerms terms) {
    this.effectiveFrom = terms.effectiveFrom();
    this.model = terms.model();
    this.unitPrice = terms.unitPrice();
    this.tiers = terms.tiers();
  }

  PriceTerms getTerms() {
    return new PriceTerms(effectiveFrom, model, unitPrice, tiers);
  }

  UUID getId() {
    return id;
  }

  UUID getServiceId() {
    return serviceId;
  }
}
