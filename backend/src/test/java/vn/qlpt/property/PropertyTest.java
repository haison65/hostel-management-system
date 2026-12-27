package vn.qlpt.property;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static vn.qlpt.ApiClient.expectError;
import static vn.qlpt.ApiClient.expectInvalid;
import static vn.qlpt.Requests.body;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.qlpt.ApiClient;
import vn.qlpt.IntegrationTest;
import vn.qlpt.TestClock;
import vn.qlpt.TestData;
import vn.qlpt.TestData.Account;

@IntegrationTest
class PropertyTest {

  private static final Map<String, Object> HOA_MAI =
      Map.of("name", "Hoa Mai", "address", "1 Đường Thử");

  @Autowired JdbcTemplate jdbc;
  @Autowired TestData data;
  @Autowired TestClock clock;

  private Account owner;
  private ApiClient api;

  @BeforeEach
  void logIn() throws Exception {
    owner = data.owner();
    api = data.client(owner);
  }

  @Test
  void FRPROP01_newPropertyHasTheDefaultsOfTheSpecification() throws Exception {
    UUID id = api.create("/properties", HOA_MAI);

    api.get("/properties/" + id)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name").value("Hoa Mai"))
        .andExpect(jsonPath("$.address").value("1 Đường Thử"))
        .andExpect(jsonPath("$.billingDay").value(1))
        .andExpect(jsonPath("$.dueDays").value(5))
        .andExpect(jsonPath("$.holdHours").value(48))
        .andExpect(jsonPath("$.bankAccountId").isEmpty())
        .andExpect(jsonPath("$.archivedAt").isEmpty());
  }

  @Test
  void FRPROP01_everyFieldIsSaved() throws Exception {
    UUID account = data.bankAccount(owner);

    UUID id =
        api.create(
            "/properties",
            body(
                "name",
                " Hoa Mai ",
                "address",
                "1 Đường Thử",
                "billingDay",
                28,
                "dueDays",
                30,
                "holdHours",
                720,
                "bankAccountId",
                account));

    api.get("/properties/" + id)
        .andExpect(jsonPath("$.name").value("Hoa Mai"))
        .andExpect(jsonPath("$.billingDay").value(28))
        .andExpect(jsonPath("$.dueDays").value(30))
        .andExpect(jsonPath("$.holdHours").value(720))
        .andExpect(jsonPath("$.bankAccountId").value(account.toString()));
  }

  @ParameterizedTest
  @CsvSource({
    "billingDay, 0",
    "billingDay, 29",
    "dueDays, 0",
    "dueDays, 31",
    "holdHours, 0",
    "holdHours, 721"
  })
  void FRPROP01_numbersOutsideTheirRangeAreRefused(String field, int value) throws Exception {
    Map<String, Object> tooFar = body("name", "Hoa Mai", "address", "1 Đường Thử", field, value);

    expectInvalid(api.post("/properties", tooFar), field);
    expectInvalid(api.patch("/properties/" + data.property(owner), Map.of(field, value)), field);
  }

  @ParameterizedTest
  @ValueSource(strings = {"name", "address"})
  void FRPROP01_nameAndAddressAreRequired(String field) throws Exception {
    Map<String, Object> blank = body("name", "Hoa Mai", "address", "1 Đường Thử");
    blank.put(field, "  ");

    expectInvalid(api.post("/properties", blank), field);
    expectInvalid(api.patch("/properties/" + data.property(owner), Map.of(field, "  ")), field);
  }

  @Test
  void FRPROP01_changingOneFieldKeepsTheOthers() throws Exception {
    UUID account = data.bankAccount(owner);
    UUID id =
        api.create(
            "/properties",
            body(
                "name",
                "Hoa Mai",
                "address",
                "1 Đường Thử",
                "billingDay",
                25,
                "bankAccountId",
                account));

    api.patch("/properties/" + id, Map.of("dueDays", 7))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.dueDays").value(7));

    api.get("/properties/" + id)
        .andExpect(jsonPath("$.name").value("Hoa Mai"))
        .andExpect(jsonPath("$.billingDay").value(25))
        .andExpect(jsonPath("$.dueDays").value(7))
        .andExpect(jsonPath("$.bankAccountId").value(account.toString()));
  }

  @Test
  void FRPROP01_theReceivingAccountCanBeTakenAway() throws Exception {
    UUID id = data.property(owner);
    api.patch("/properties/" + id, Map.of("bankAccountId", data.bankAccount(owner)))
        .andExpect(jsonPath("$.bankAccountId").isNotEmpty());

    api.patch("/properties/" + id, body("bankAccountId", null))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.bankAccountId").isEmpty());
  }

  @Test
  void FRAUTH04_theAccountOfAnotherOwnerLooksMissing() throws Exception {
    UUID stranger = data.bankAccount(data.owner());
    UUID id = data.property(owner);

    expectError(
        api.patch("/properties/" + id, Map.of("bankAccountId", stranger)), 404, "NOT_FOUND");
    expectError(
        api.post(
            "/properties",
            body("name", "Hoa Mai", "address", "1 Đường Thử", "bankAccountId", stranger)),
        404,
        "NOT_FOUND");
  }

  @Test
  void FRPROP01_anAccountOutOfUseCannotBeChosenButMayStay() throws Exception {
    UUID account = data.bankAccount(owner);
    UUID before = data.property(owner);
    api.patch("/properties/" + before, Map.of("bankAccountId", account)).andExpect(status().isOk());
    jdbc.update("UPDATE bank_accounts SET active = false WHERE id = ?", account);

    expectInvalid(
        api.patch("/properties/" + data.property(owner), Map.of("bankAccountId", account)),
        "bankAccountId");
    // The settings form sends the unchanged account together with the new name
    api.patch("/properties/" + before, Map.of("name", "Hoa Lan", "bankAccountId", account))
        .andExpect(status().isOk());
  }

  @Test
  void FRAUTH04_theListShowsOnlyMyProperties() throws Exception {
    data.property(data.owner());
    UUID mine = data.property(owner);

    api.get("/properties")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.total").value(1))
        .andExpect(jsonPath("$.items[0].id").value(mine.toString()));
  }

  @ParameterizedTest
  @ValueSource(strings = {"PENDING", "ACTIVE"})
  void FRPROP01_aPropertyWithAnOpenContractCannotBeArchived(String status) throws Exception {
    UUID id = data.property(owner);
    data.room(id, "P101");
    data.contract(owner, data.room(id, "P102"), status);

    expectError(api.post("/properties/" + id + "/archive", Map.of()), 409, "HAS_OPEN_CONTRACT");

    api.get("/properties/" + id).andExpect(jsonPath("$.archivedAt").isEmpty());
  }

  @Test
  void FRPROP01_archivingKeepsThePropertyAndItsFirstDate() throws Exception {
    UUID archived = data.property(owner);
    data.contract(owner, data.room(archived, "P101"), "ENDED");
    data.contract(owner, data.room(archived, "P102"), "CANCELLED");
    // An open contract elsewhere does not matter
    UUID other = data.property(owner);
    data.contract(owner, data.room(other, "P101"), "ACTIVE");

    api.post("/properties/" + archived + "/archive", Map.of())
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.archivedAt").value("2027-03-01T08:00:00+07:00"));
    clock.advance(Duration.ofDays(1));
    api = data.client(owner); // the old access token has expired
    api.post("/properties/" + archived + "/archive", Map.of())
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.archivedAt").value("2027-03-01T08:00:00+07:00"));

    // Still listed, after the ones in use
    api.get("/properties")
        .andExpect(jsonPath("$.total").value(2))
        .andExpect(jsonPath("$.items[0].id").value(other.toString()))
        .andExpect(jsonPath("$.items[1].id").value(archived.toString()));
  }
}
