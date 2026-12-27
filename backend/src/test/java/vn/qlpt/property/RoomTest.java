package vn.qlpt.property;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static vn.qlpt.ApiClient.expectError;
import static vn.qlpt.ApiClient.expectInvalid;
import static vn.qlpt.Requests.body;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.qlpt.ApiClient;
import vn.qlpt.IntegrationTest;
import vn.qlpt.Parallel;
import vn.qlpt.TestData;
import vn.qlpt.TestData.Account;

@IntegrationTest
class RoomTest {

  @Autowired JdbcTemplate jdbc;
  @Autowired TestData data;

  private Account owner;
  private ApiClient api;
  private UUID property;

  @BeforeEach
  void logIn() throws Exception {
    owner = data.owner();
    api = data.client(owner);
    property = data.property(owner);
  }

  private String rooms() {
    return "/properties/" + property + "/rooms";
  }

  private static Map<String, Object> newRooms(String... codes) {
    return body("codes", List.of(codes), "baseRent", 2500000);
  }

  private int roomCount() {
    return jdbc.queryForObject("SELECT count(*) FROM rooms", Integer.class);
  }

  @Test
  void FRPROP02_oneRoomIsCreatedWithEveryField() throws Exception {
    api.post(
            rooms(),
            body(
                "codes",
                List.of(" P101 "),
                "floor",
                1,
                "baseRent",
                2500000,
                "maxOccupants",
                3,
                "maintenance",
                true,
                "note",
                "Gần cầu thang"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.length()").value(1))
        .andExpect(jsonPath("$[0].id").isNotEmpty())
        .andExpect(jsonPath("$[0].code").value("P101"))
        .andExpect(jsonPath("$[0].floor").value(1))
        .andExpect(jsonPath("$[0].baseRent").value(2500000))
        .andExpect(jsonPath("$[0].maxOccupants").value(3))
        .andExpect(jsonPath("$[0].maintenance").value(true))
        .andExpect(jsonPath("$[0].note").value("Gần cầu thang"));
  }

  @Test
  void FRPROP02_aRowOfRoomsIsCreatedAtOnceWithTheSameRent() throws Exception {
    String[] row =
        IntStream.rangeClosed(101, 110).mapToObj(number -> "P" + number).toArray(String[]::new);

    api.post(rooms(), newRooms(row))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$[*].code").value(contains(row)));

    api.get(rooms())
        .andExpect(jsonPath("$.total").value(10))
        .andExpect(jsonPath("$.items[*].code").value(contains(row)))
        .andExpect(jsonPath("$.items[*].baseRent").value(everyItem(is(2500000))))
        // The default of the schema
        .andExpect(jsonPath("$.items[*].maxOccupants").value(everyItem(is(4))));
  }

  @Test
  void FRPROP02_aTakenCodeRefusesTheWholeRowAndIsNamed() throws Exception {
    data.room(property, "P102");

    expectInvalid(api.post(rooms(), newRooms("P101", "P102", "P103")), "codes")
        .andExpect(jsonPath("$.errors[0].message").value(containsString("P102")));

    assertThat(roomCount()).isEqualTo(1);
  }

  @Test
  void FRPROP02_theSameCodeTwiceInOneRowIsRefused() throws Exception {
    expectInvalid(api.post(rooms(), newRooms("P101", " P101")), "codes");

    assertThat(roomCount()).isZero();
  }

  @Test
  void FRPROP02_twoPropertiesMayUseTheSameCode() throws Exception {
    data.room(data.property(owner), "P101");

    api.post(rooms(), newRooms("P101")).andExpect(status().isCreated());
  }

  @Test
  void BR21_parallelRequestsCreateTheRoomOnce() throws Exception {
    List<Integer> statuses =
        Parallel.run(
            6, () -> api.post(rooms(), newRooms("P101")).andReturn().getResponse().getStatus());

    assertThat(statuses).containsExactlyInAnyOrder(201, 400, 400, 400, 400, 400);
    assertThat(roomCount()).isEqualTo(1);
  }

  @Test
  void FRPROP02_roomsNeedACode() throws Exception {
    expectInvalid(api.post(rooms(), body("codes", List.of(), "baseRent", 2500000)), "codes");
    api.post(rooms(), newRooms("P101", "  "))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[0].field").value("codes[1]"));
    expectInvalid(api.post(rooms(), body("codes", List.of("P101"))), "baseRent");
  }

  @ParameterizedTest
  @CsvSource({"baseRent, -1", "maxOccupants, 0", "maxOccupants, 21"})
  void FRPROP02_numbersOutsideTheirRangeAreRefused(String field, long value) throws Exception {
    Map<String, Object> room = newRooms("P101");
    room.put(field, value);

    expectInvalid(api.post(rooms(), room), field);
    expectInvalid(api.patch("/rooms/" + data.room(property, "P101"), Map.of(field, value)), field);
  }

  /** SRS 7.1. Without this check, 0.9 dong would disappear without a word. */
  @Test
  void BR04_moneyWithAFractionIsRefusedInsteadOfCut() throws Exception {
    Map<String, Object> room = newRooms("P101");
    room.put("baseRent", 2500000.9);

    expectError(api.post(rooms(), room), 400, "VALIDATION_ERROR");
  }

  @Test
  void FRPROP02_changingOneFieldKeepsTheOthers() throws Exception {
    api.post(
        rooms(),
        body("codes", List.of("P101"), "floor", 1, "baseRent", 2500000, "note", "Gần cầu thang"));
    String id = ApiClient.read(api.get(rooms()), "$.items[0].id");

    api.patch("/rooms/" + id, Map.of("baseRent", 2600000))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.code").value("P101"))
        .andExpect(jsonPath("$.floor").value(1))
        .andExpect(jsonPath("$.baseRent").value(2600000))
        .andExpect(jsonPath("$.note").value("Gần cầu thang"));

    api.patch("/rooms/" + id, body("code", "P201", "floor", null, "note", null))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.code").value("P201"))
        .andExpect(jsonPath("$.floor").isEmpty())
        .andExpect(jsonPath("$.baseRent").value(2600000))
        .andExpect(jsonPath("$.note").isEmpty());
  }

  @Test
  void FRPROP02_aRoomCannotTakeTheCodeOfAnother() throws Exception {
    data.room(property, "P101");
    UUID room = data.room(property, "P102");

    expectInvalid(api.patch("/rooms/" + room, Map.of("code", "P101")), "code");
    expectInvalid(api.patch("/rooms/" + room, Map.of("code", " ")), "code");
  }

  /** P5 splits PENDING into waiting for the deposit and deposit received (BR-26). */
  @Test
  void FRPROP02_theStatusFollowsTheContracts() throws Exception {
    data.room(property, "P101");
    data.contract(owner, data.room(property, "P102"), "ACTIVE");
    data.contract(owner, data.room(property, "P103"), "PENDING");
    UUID nextTenantReady = data.room(property, "P104");
    data.contract(owner, nextTenantReady, "ACTIVE");
    data.contract(owner, nextTenantReady, "PENDING");
    data.contract(owner, data.room(property, "P105"), "ENDED");
    data.contract(owner, data.room(property, "P106"), "CANCELLED");
    data.room(property, "P107");
    jdbc.update("UPDATE rooms SET maintenance = true WHERE code IN ('P102', 'P107')");

    api.get(rooms())
        .andExpect(
            jsonPath("$.items[*].status")
                .value(
                    contains(
                        "VACANT",
                        "OCCUPIED",
                        "PENDING",
                        "OCCUPIED",
                        "VACANT",
                        "VACANT",
                        "MAINTENANCE")));
  }
}
