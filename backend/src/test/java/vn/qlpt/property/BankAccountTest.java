package vn.qlpt.property;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static vn.qlpt.ApiClient.expectInvalid;
import static vn.qlpt.ApiClient.read;
import static vn.qlpt.Requests.body;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;
import vn.qlpt.ApiClient;
import vn.qlpt.IntegrationTest;
import vn.qlpt.TestData;
import vn.qlpt.TestData.Account;
import vn.qlpt.shared.crypto.Encryption;

@IntegrationTest
@ExtendWith(OutputCaptureExtension.class)
class BankAccountTest {

  /** The account of SRS 7.8 and 8.1 */
  private static final Map<String, Object> VIETCOMBANK =
      Map.of("bankBin", "970436", "accountNumber", "0123456789", "accountHolder", "CHU TRO MAU");

  @Autowired JdbcTemplate jdbc;
  @Autowired TestData data;
  @Autowired Encryption encryption;

  private Account owner;
  private ApiClient api;

  @BeforeEach
  void logIn() throws Exception {
    owner = data.owner();
    api = data.client(owner);
  }

  private byte[] storedSecret(String id) {
    return jdbc.queryForObject(
        "SELECT webhook_secret_enc FROM bank_accounts WHERE id = ?::uuid", byte[].class, id);
  }

  @Test
  void FRPROP05_banksHaveUniqueSixDigitBins() throws Exception {
    ResultActions banks = api.get("/banks?size=100").andExpect(status().isOk());

    banks
        .andExpect(
            jsonPath("$.items[?(@.bin == '970436')].shortName").value(hasItem("Vietcombank")))
        .andExpect(jsonPath("$.items[0].name").isNotEmpty());
    List<String> bins = read(banks, "$.items[*].bin");
    assertThat(bins)
        .hasSizeGreaterThan(50)
        .doesNotHaveDuplicates()
        .allMatch(b -> b.matches("\\d{6}"));
  }

  @Test
  void FRPROP05_theWebhookAddressBelongsToTheAccount() throws Exception {
    ResultActions created =
        api.post("/bank-accounts", VIETCOMBANK)
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.bankName").value("Vietcombank"))
            .andExpect(jsonPath("$.accountNumber").value("0123456789"))
            .andExpect(jsonPath("$.accountHolder").value("CHU TRO MAU"))
            .andExpect(jsonPath("$.active").value(true))
            .andExpect(jsonPath("$.lastWebhookAt").isEmpty());

    String id = read(created, "$.id");
    created.andExpect(
        jsonPath("$.webhookUrl").value("https://qlpt.example.com/api/v1/webhooks/sepay/" + id));
  }

  @Test
  void NFRSEC04_theSecretIsShownOnceAndStoredEncrypted(CapturedOutput output) throws Exception {
    ResultActions created = api.post("/bank-accounts", VIETCOMBANK);
    String secret = read(created, "$.webhookSecret");
    String id = read(created, "$.id");

    assertThat(Base64.getUrlDecoder().decode(secret)).hasSize(32);
    assertThat(new String(storedSecret(id), StandardCharsets.ISO_8859_1)).doesNotContain(secret);
    assertThat(encryption.decrypt(storedSecret(id))).isEqualTo(secret);
    api.get("/bank-accounts")
        .andExpect(jsonPath("$.items[0].id").value(id))
        .andExpect(jsonPath("$.items[0].webhookSecret").doesNotExist());
    api.patch("/bank-accounts/" + id, Map.of("accountHolder", "CHU TRO"))
        .andExpect(jsonPath("$.webhookSecret").doesNotExist());
    assertThat(output.getAll()).doesNotContain(secret);
  }

  @Test
  void FRPROP05_aNewSecretReplacesTheOldOneAndIsLogged(CapturedOutput output) throws Exception {
    ResultActions created = api.post("/bank-accounts", VIETCOMBANK);
    String old = read(created, "$.webhookSecret");
    String id = read(created, "$.id");

    String current =
        read(
            api.post("/bank-accounts/" + id + "/rotate-secret", Map.of())
                .andExpect(status().isOk()),
            "$.webhookSecret");

    assertThat(current).isNotEqualTo(old);
    assertThat(encryption.decrypt(storedSecret(id))).isEqualTo(current);
    // FR-AUD-01: one line, without the secret
    Map<String, Object> line = jdbc.queryForMap("SELECT * FROM audit_logs");
    assertThat(line)
        .containsEntry("owner_id", owner.id())
        .containsEntry("actor_id", owner.id())
        .containsEntry("entity_type", "BANK_ACCOUNT")
        .containsEntry("entity_id", UUID.fromString(id))
        .containsEntry("action", "WEBHOOK_SECRET_ROTATED")
        .containsEntry("before_data", null)
        .containsEntry("after_data", null);
    assertThat(output.getAll()).doesNotContain(old, current);
  }

  @Test
  void FRPROP05_anUnknownBankIsRefused() throws Exception {
    expectInvalid(
        api.post(
            "/bank-accounts",
            Map.of("bankBin", "000000", "accountNumber", "1", "accountHolder", "A")),
        "bankBin");
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "0123 456", "01234567890123456789", "0123-456"})
  void FRPROP05_theAccountNumberFitsIntoAQrCode(String number) throws Exception {
    expectInvalid(
        api.post(
            "/bank-accounts",
            Map.of("bankBin", "970436", "accountNumber", number, "accountHolder", "A")),
        "accountNumber");
  }

  @Test
  void FRPROP05_anAccountIsAddedOnce() throws Exception {
    api.create("/bank-accounts", VIETCOMBANK);
    UUID other = data.bankAccount(owner);

    expectInvalid(api.post("/bank-accounts", VIETCOMBANK), "accountNumber");
    expectInvalid(
        api.patch("/bank-accounts/" + other, Map.of("accountNumber", "0123456789")),
        "accountNumber");
  }

  @Test
  void FRPROP05_anAccountIsCorrectedAndTakenOutOfUse() throws Exception {
    UUID id = api.create("/bank-accounts", VIETCOMBANK);

    api.patch("/bank-accounts/" + id, Map.of("bankBin", "970422"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.bankName").value("MB Bank"))
        .andExpect(jsonPath("$.accountNumber").value("0123456789"));
    api.patch("/bank-accounts/" + id, Map.of("active", false))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.bankBin").value("970422"))
        .andExpect(jsonPath("$.accountHolder").value("CHU TRO MAU"))
        .andExpect(jsonPath("$.active").value(false));
    expectInvalid(api.patch("/bank-accounts/" + id, body("accountHolder", " ")), "accountHolder");
  }

  @Test
  void FRPROP05_theLastWebhookIsShown() throws Exception {
    data.bankAccount(data.owner());
    data.bankAccount(owner);
    jdbc.update("UPDATE bank_accounts SET last_webhook_at = '2027-04-03T02:00:05Z'");

    api.get("/bank-accounts")
        .andExpect(jsonPath("$.total").value(1))
        .andExpect(jsonPath("$.items[0].lastWebhookAt").value("2027-04-03T09:00:05+07:00"));
  }
}
