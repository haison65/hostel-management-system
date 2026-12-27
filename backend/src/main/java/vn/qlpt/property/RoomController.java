package vn.qlpt.property;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.qlpt.property.RoomService.NewRooms;
import vn.qlpt.property.RoomService.RoomChanges;
import vn.qlpt.property.RoomService.RoomWithStatus;
import vn.qlpt.shared.web.CurrentUserId;
import vn.qlpt.shared.web.PageQuery;
import vn.qlpt.shared.web.PageResponse;

@RestController
@RequestMapping("/api/v1")
class RoomController {

  record RoomResponse(
      UUID id,
      String code,
      Short floor,
      long baseRent,
      int maxOccupants,
      boolean maintenance,
      String note,
      RoomStatus status) {
    static RoomResponse of(RoomWithStatus view) {
      Room room = view.room();
      return new RoomResponse(
          room.getId(),
          room.getCode(),
          room.getFloor(),
          room.getBaseRent(),
          room.getMaxOccupants(),
          room.isMaintenance(),
          room.getNote(),
          view.status());
    }
  }

  private final RoomService rooms;

  RoomController(RoomService rooms) {
    this.rooms = rooms;
  }

  @GetMapping("/properties/{id}/rooms")
  PageResponse<RoomResponse> list(
      @CurrentUserId UUID ownerId, @PathVariable UUID id, @Valid PageQuery page) {
    return PageResponse.of(rooms.list(ownerId, id, page.pageable()), RoomResponse::of);
  }

  @PostMapping("/properties/{id}/rooms")
  @ResponseStatus(HttpStatus.CREATED)
  List<RoomResponse> create(
      @CurrentUserId UUID ownerId, @PathVariable UUID id, @Valid @RequestBody NewRooms body) {
    return rooms.create(ownerId, id, body).stream().map(RoomResponse::of).toList();
  }

  @PatchMapping("/rooms/{id}")
  RoomResponse change(
      @CurrentUserId UUID ownerId, @PathVariable UUID id, @Valid @RequestBody RoomChanges body) {
    return RoomResponse.of(rooms.change(ownerId, id, body));
  }
}
