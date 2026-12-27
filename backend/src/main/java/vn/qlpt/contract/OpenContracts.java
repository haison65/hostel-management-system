package vn.qlpt.contract;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/** What other modules may ask about contracts. P4 brings the contracts themselves. */
@Service
public class OpenContracts {

  public enum Stage {
    PENDING,
    ACTIVE
  }

  private record RoomStage(UUID roomId, Stage status) {}

  private final JdbcClient jdbc;

  OpenContracts(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  /**
   * Rooms without an open contract are missing from the result. A room can have both: one person
   * still lives there and the next one has signed. Then it counts as ACTIVE.
   */
  public Map<UUID, Stage> ofRooms(Collection<UUID> roomIds) {
    Map<UUID, Stage> stages = new HashMap<>();
    if (roomIds.isEmpty()) {
      return stages;
    }
    jdbc.sql(
            """
            SELECT room_id, status FROM contracts
            WHERE room_id IN (:roomIds) AND status IN ('PENDING','ACTIVE')
            """)
        .param("roomIds", roomIds)
        .query(RoomStage.class)
        .list()
        .forEach(
            row -> stages.merge(row.roomId(), row.status(), (a, b) -> a == Stage.ACTIVE ? a : b));
    return stages;
  }
}
