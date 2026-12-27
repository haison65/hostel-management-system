package vn.qlpt.property;

import vn.qlpt.contract.OpenContracts.Stage;

/** Worked out when a room is read, never stored (FR-PROP-02). */
enum RoomStatus {
  OCCUPIED,
  /** Somebody has a contract but has not moved in. P5 tells whether the deposit came (BR-26). */
  PENDING,
  MAINTENANCE,
  VACANT;

  /**
   * @param contract the open contract of the room, or null
   */
  static RoomStatus of(Room room, Stage contract) {
    if (contract == Stage.ACTIVE) {
      return OCCUPIED;
    }
    if (contract == Stage.PENDING) {
      return PENDING;
    }
    return room.isMaintenance() ? MAINTENANCE : VACANT;
  }
}
