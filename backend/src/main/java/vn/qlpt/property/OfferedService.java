package vn.qlpt.property;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import vn.qlpt.property.ServiceCatalog.NewService;
import vn.qlpt.property.ServiceCatalog.ServiceChanges;

/** Something a property charges for besides the rent. "Service" alone is a word of Spring. */
@Entity
@Table(name = "services")
class OfferedService {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  private UUID propertyId;
  private String name;

  @Enumerated(EnumType.STRING)
  private ServiceKind kind;

  @Enumerated(EnumType.STRING)
  private Utility utility;

  private String unit;
  private boolean active = true;
  private Instant createdAt;

  protected OfferedService() {}

  OfferedService(UUID propertyId, NewService input, Instant now) {
    this.propertyId = propertyId;
    this.name = input.name();
    this.kind = input.kind();
    this.utility = input.utility();
    this.unit = input.unit();
    this.createdAt = now;
  }

  void change(ServiceChanges changes) {
    if (changes.name() != null) name = changes.name();
    if (changes.active() != null) active = changes.active();
  }

  boolean isElectricity() {
    return utility == Utility.ELECTRICITY;
  }

  UUID getId() {
    return id;
  }

  String getName() {
    return name;
  }

  ServiceKind getKind() {
    return kind;
  }

  Utility getUtility() {
    return utility;
  }

  String getUnit() {
    return unit;
  }

  boolean isActive() {
    return active;
  }
}
