package vn.qlpt.property;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import vn.qlpt.property.RoomService.NewRooms;
import vn.qlpt.property.RoomService.RoomChanges;

@Entity
@Table(name = "rooms")
class Room {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  private UUID propertyId;
  private String code;
  private Short floor;
  private long baseRent;
  private short maxOccupants;
  private boolean maintenance;
  private String note;
  private Instant createdAt;
  private Instant updatedAt;

  protected Room() {}

  Room(UUID propertyId, String code, NewRooms input, Instant now) {
    this.propertyId = propertyId;
    this.code = code;
    this.floor = input.floor();
    this.baseRent = input.baseRent();
    this.maxOccupants = input.maxOccupants();
    this.maintenance = input.maintenance();
    this.note = input.note();
    this.createdAt = now;
    this.updatedAt = now;
  }

  void change(RoomChanges changes, Instant now) {
    if (changes.code() != null) code = changes.code();
    if (changes.floor() != null) floor = changes.floor().orElse(null);
    if (changes.baseRent() != null) baseRent = changes.baseRent();
    if (changes.maxOccupants() != null) maxOccupants = changes.maxOccupants();
    if (changes.maintenance() != null) maintenance = changes.maintenance();
    if (changes.note() != null) note = changes.note().orElse(null);
    updatedAt = now;
  }

  UUID getId() {
    return id;
  }

  String getCode() {
    return code;
  }

  Short getFloor() {
    return floor;
  }

  long getBaseRent() {
    return baseRent;
  }

  short getMaxOccupants() {
    return maxOccupants;
  }

  boolean isMaintenance() {
    return maintenance;
  }

  String getNote() {
    return note;
  }
}
