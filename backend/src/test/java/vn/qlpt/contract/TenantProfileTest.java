package vn.qlpt.contract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static vn.qlpt.ApiClient.expectError;
import static vn.qlpt.ApiClient.expectInvalid;
import static vn.qlpt.Requests.body;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.qlpt.ApiClient;
import vn.qlpt.IntegrationTest;
import vn.qlpt.TestClock;
import vn.qlpt.TestData;
import vn.qlpt.TestData.Account;
import vn.qlpt.shared.crypto.Encryption;

@IntegrationTest
@ExtendWith(OutputCaptureExtension.class)
class TenantProfileTest {

  /** Made up (NFR-PRI-04) */
  private static final String ID_NUMBER = "001204012345";

  @Autowired JdbcTemplate jdbc;
  @Autowired TestData data;
  @Autowired TestClock clock;
  @Autowired Encryption encryption;

  private Account owner;
  private ApiClient api;

  @BeforeEach
  void logIn() throws Exception {
    owner = data.owner();
    api = data.client(owner);
  }

  private UUID withIdNumber() throws Exception {
    return api.create(
        "/tenants",
        body("fullName", "Người thuê 01", "consent", true, "idNumber", "001 204 012 345"));
  }

  private byte[] storedIdNumber(UUID id) {
    return jdbc.queryForObject("SELECT id_number_enc FROM tenants WHERE id = ?", byte[].class, id);
  }

  @Test
  void FRCONT01_onlyTheNameIsRequired() throws Exception {
    UUID id = api.create("/tenants", Map.of("fullName", " Người thuê 01 "));

    api.get("/tenants/" + id)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.fullName").value("Người thuê 01"))
        .andExpect(jsonPath("$.phone").isEmpty())
        .andExpect(jsonPath("$.email").isEmpty())
        .andExpect(jsonPath("$.idNumberLast4").isEmpty())
        .andExpect(jsonPath("$.consentAt").isEmpty())
        .andExpect(jsonPath("$.hasAccount").value(false));
    expectInvalid(api.post("/tenants", Map.of("phone", "0901234567")), "fullName");
  }

  /** A web form sends an empty text for a field that was left empty. */
  @Test
  void FRCONT01_emptyOptionalFieldsCountAsMissing() throws Exception {
    api.post(
            "/tenants",
            Map.of("fullName", "Người thuê 01", "phone", "", "email", " ", "idNumber", ""))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.phone").isEmpty())
        .andExpect(jsonPath("$.email").isEmpty())
        .andExpect(jsonPath("$.idNumberLast4").isEmpty());
  }

  @Test
  void NFRSEC04_theIdNumberIsEncryptedAndOnlyItsEndIsShown() throws Exception {
    UUID id = withIdNumber();

    String profile =
        api.get("/tenants/" + id)
            .andExpect(jsonPath("$.idNumberLast4").value("2345"))
            .andExpect(jsonPath("$.consentAt").value("2027-03-01T08:00:00+07:00"))
            .andReturn()
            .getResponse()
            .getContentAsString();

    assertThat(profile).doesNotContain(ID_NUMBER);
    assertThat(new String(storedIdNumber(id), StandardCharsets.ISO_8859_1))
        .doesNotContain(ID_NUMBER);
    assertThat(encryption.decrypt(storedIdNumber(id))).isEqualTo(ID_NUMBER);
    assertThat(jdbc.queryForObject("SELECT t::text FROM tenants t", String.class))
        .doesNotContain(ID_NUMBER);
  }

  @Test
  void NFRPRI03_theIdNumberNeverReachesTheLog(CapturedOutput output) throws Exception {
    withIdNumber();
    expectError(
        api.post("/tenants", Map.of("fullName", "Người thuê 02", "idNumber", ID_NUMBER)),
        422,
        "CONSENT_REQUIRED");
    expectInvalid(
        api.post(
            "/tenants",
            Map.of("fullName", "Người thuê 02", "consent", true, "idNumber", ID_NUMBER + "X")),
        "idNumber");

    assertThat(output.getAll()).doesNotContain(ID_NUMBER);
  }

  @Test
  void FRCONT01_theIdNumberNeedsTheConsentOfThePerson() throws Exception {
    Map<String, Object> withoutConsent = Map.of("fullName", "Người thuê 01", "idNumber", ID_NUMBER);
    UUID id = data.profile(owner, null);

    expectError(api.post("/tenants", withoutConsent), 422, "CONSENT_REQUIRED");
    expectError(
        api.patch("/tenants/" + id, Map.of("idNumber", ID_NUMBER)), 422, "CONSENT_REQUIRED");

    assertThat(storedIdNumber(id)).isNull();
    api.patch("/tenants/" + id, Map.of("consent", true, "idNumber", ID_NUMBER))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.idNumberLast4").value("2345"));
  }

  @Test
  void FRCONT01_withoutConsentTheIdNumberCannotStay() throws Exception {
    UUID id = withIdNumber();

    expectError(api.patch("/tenants/" + id, Map.of("consent", false)), 422, "CONSENT_REQUIRED");
    assertThat(storedIdNumber(id)).isNotNull();

    api.patch("/tenants/" + id, body("consent", false, "idNumber", null))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.idNumberLast4").isEmpty())
        .andExpect(jsonPath("$.consentAt").isEmpty());
    assertThat(storedIdNumber(id)).isNull();
  }

  @Test
  void FRCONT01_theTimeOfTheConsentStaysTheFirstOne() throws Exception {
    UUID id = withIdNumber();
    clock.advance(Duration.ofDays(1));
    api = data.client(owner); // the old access token has expired

    api.patch("/tenants/" + id, Map.of("consent", true, "phone", "0901234567"))
        .andExpect(jsonPath("$.consentAt").value("2027-03-01T08:00:00+07:00"));
  }

  @Test
  void FRCONT01_changingOneFieldKeepsTheOthers() throws Exception {
    UUID id =
        api.create(
            "/tenants",
            body(
                "fullName", "Người thuê 01",
                "phone", "+84 90 123 4567",
                "email", "nguoithue01@example.com",
                "consent", true,
                "idNumber", ID_NUMBER));

    api.patch("/tenants/" + id, Map.of("fullName", "Người thuê 02"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.fullName").value("Người thuê 02"))
        .andExpect(jsonPath("$.phone").value("+84 90 123 4567"))
        .andExpect(jsonPath("$.email").value("nguoithue01@example.com"))
        .andExpect(jsonPath("$.idNumberLast4").value("2345"));
    api.patch("/tenants/" + id, body("phone", null, "email", ""))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.phone").isEmpty())
        .andExpect(jsonPath("$.email").isEmpty())
        .andExpect(jsonPath("$.idNumberLast4").value("2345"));
  }

  @ParameterizedTest
  @CsvSource({
    "email, khong-phai-email",
    "phone, goi cho toi",
    "phone, 123",
    "idNumber, 12345",
    "idNumber, 00120401234A",
    "idNumber, 001204-12345",
    "idNumber, 001204012345678901234"
  })
  void FRCONT01_unlikelyValuesAreRefused(String field, String value) throws Exception {
    expectInvalid(
        api.post("/tenants", body("fullName", "Người thuê 01", "consent", true, field, value)),
        field);
    expectInvalid(
        api.patch("/tenants/" + data.profile(owner, null), body("consent", true, field, value)),
        field);
  }

  @ParameterizedTest
  @ValueSource(strings = {"001204012345", "012345678", "C1234567"})
  void FRCONT01_citizenCardsOldCardsAndPassportsAreAccepted(String number) throws Exception {
    api.post("/tenants", Map.of("fullName", "Người thuê 01", "consent", true, "idNumber", number))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.idNumberLast4").value(number.substring(number.length() - 4)));
  }

  @Test
  void FRAUTH03_theProfileShowsWhetherThePersonHasAnAccount() throws Exception {
    Account tenant = data.tenant();
    UUID id = data.profile(owner, tenant.email());
    data.link(id, tenant);

    api.get("/tenants/" + id).andExpect(jsonPath("$.hasAccount").value(true));
  }

  @Test
  void FRAUTH04_theListShowsOnlyMyTenants() throws Exception {
    data.profile(data.owner(), "nguoila@example.com");
    UUID mine = data.profile(owner, "nguoithue01@example.com");

    api.get("/tenants")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.total").value(1))
        .andExpect(jsonPath("$.items[0].id").value(mine.toString()))
        .andExpect(jsonPath("$.items[0].fullName").value("Người thuê 01"));
  }
}
