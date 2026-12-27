package vn.qlpt.property;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.qlpt.contract.OpenContracts;
import vn.qlpt.contract.OpenContracts.Stage;
import vn.qlpt.shared.error.Constraints;
import vn.qlpt.shared.error.InvalidFieldException;
import vn.qlpt.shared.web.NullOrNotBlank;
import vn.qlpt.shared.web.Texts;

/** FR-PROP-02 */
@Service
class RoomService {

  /** One room, or a row of rooms that differ in their code only. */
  record NewRooms(
      @NotNull @Size(min = 1, max = 100, message = "Cần từ {min} đến {max} phòng mỗi lần")
          List<@NotBlank String> codes,
      Short floor,
      @NotNull @PositiveOrZero Long baseRent,
      @Min(1) @Max(20) Short maxOccupants,
      Boolean maintenance,
      String note) {
    NewRooms {
      codes = codes == null ? null : codes.stream().map(Texts::strip).toList();
      // The defaults of the schema
      maxOccupants = maxOccupants == null ? 4 : maxOccupants;
      maintenance = maintenance != null && maintenance;
      note = Texts.emptyToNull(note);
    }
  }

  /** Null keeps the value. An empty Optional removes it. */
  record RoomChanges(
      @NullOrNotBlank String code,
      Optional<Short> floor,
      @PositiveOrZero Long baseRent,
      @Min(1) @Max(20) Short maxOccupants,
      Boolean maintenance,
      Optional<String> note) {
    RoomChanges {
      code = Texts.strip(code);
      note = Texts.emptyToRemoved(note);
    }
  }

  record RoomWithStatus(Room room, RoomStatus status) {}

  private final RoomRepository rooms;
  private final PropertyRepository properties;
  private final OpenContracts openContracts;
  private final Clock clock;

  RoomService(
      RoomRepository rooms,
      PropertyRepository properties,
      OpenContracts openContracts,
      Clock clock) {
    this.rooms = rooms;
    this.properties = properties;
    this.openContracts = openContracts;
    this.clock = clock;
  }

  @Transactional(readOnly = true)
  Page<RoomWithStatus> list(UUID ownerId, UUID propertyId, Pageable page) {
    checkOwner(ownerId, propertyId);
    Page<Room> found = rooms.findByPropertyIdOrderByCode(propertyId, page);
    Map<UUID, Stage> contracts = openContracts.ofRooms(found.map(Room::getId).getContent());
    return found.map(room -> withStatus(room, contracts));
  }

  /** All rooms of the row, or none. */
  @Transactional
  List<RoomWithStatus> create(UUID ownerId, UUID propertyId, NewRooms input) {
    checkOwner(ownerId, propertyId);
    return input.codes().stream()
        .map(code -> {
          Room room = new Room(propertyId, code, input, clock.instant());
          // One by one, so that the message can name the code that is taken
          uniqueCode("codes", code, () -> rooms.saveAndFlush(room));
          return withStatus(room, Map.of());
        })
        .toList();
  }

  @Transactional
  RoomWithStatus change(UUID ownerId, UUID id, RoomChanges changes) {
    Room room = rooms.lock(id, ownerId).orElseThrow(PropertyService::none);
    room.change(changes, clock.instant());
    uniqueCode("code", room.getCode(), rooms::flush);
    return withStatus(room, openContracts.ofRooms(List.of(id)));
  }

  private static RoomWithStatus withStatus(Room room, Map<UUID, Stage> contracts) {
    return new RoomWithStatus(room, RoomStatus.of(room, contracts.get(room.getId())));
  }

  private static void uniqueCode(String field, String code, Runnable write) {
    Constraints.unique(
        "rooms_property_id_code_key",
        write,
        () -> new InvalidFieldException(field, "Nhà trọ này đã có phòng %s".formatted(code)));
  }

  private void checkOwner(UUID ownerId, UUID propertyId) {
    if (!properties.existsByIdAndOwnerId(propertyId, ownerId)) {
      throw PropertyService.none();
    }
  }
}
