package vn.qlpt.property;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static vn.qlpt.ApiClient.expectError;
import static vn.qlpt.ApiClient.expectInvalid;
import static vn.qlpt.Requests.body;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;
import vn.qlpt.ApiClient;
import vn.qlpt.IntegrationTest;
import vn.qlpt.Parallel;
import vn.qlpt.TestClock;
import vn.qlpt.TestData;
import vn.qlpt.TestData.Account;

@IntegrationTest
class ServicePriceTest {

  /** SRS appendix E */
  private static final List<Map<String, Object>> GOVERNMENT_TIERS =
      List.of(
          body("upTo", 100, "price", 1901),
          body("upTo", 200, "price", 2289),
          body("upTo", 400, "price", 2894),
          body("upTo", 700, "price", 3456),
          body("upTo", null, "price", 3844));

  @Autowired JdbcTemplate jdbc;
  @Autowired TestData data;
  @Autowired TestClock clock;

  private Account owner;
  private ApiClient api;
  private UUID property;

  @BeforeEach
  void logIn() throws Exception {
    owner = data.owner();
    api = data.client(owner);
    property = data.property(owner);
  }

  private String services() {
    return "/properties/" + property + "/services";
  }

  private static Map<String, Object> flat(String from, Object unitPrice) {
    return body("effectiveFrom", from, "model", "FLAT", "unitPrice", unitPrice);
  }

  private static Map<String, Object> tiered(String from, Object tiers) {
    return body("effectiveFrom", from, "model", "TIERED", "tiers", tiers);
  }

  private static Map<String, Object> electricity(Map<String, Object> price) {
    return body(
        "name", "Điện",
        "kind", "METERED",
        "utility", "ELECTRICITY",
        "unit", "kWh",
        "price", price);
  }

  private static Map<String, Object> water(Map<String, Object> price) {
    return body(
        "name", "Nước", "kind", "METERED", "utility", "WATER", "unit", "m³", "price", price);
  }

  private String prices(UUID service) {
    return "/services/" + service + "/prices";
  }

  private double currentPrice() throws Exception {
    Number price = ApiClient.read(api.get(services()), "$.items[0].currentPrice.unitPrice");
    return price.doubleValue();
  }

  private List<Map<String, Object>> auditLog() {
    return jdbc.queryForList(
        """
        SELECT owner_id, actor_type, actor_id, entity_type, entity_id, action,
               before_data::text, after_data::text, trace_id, created_at
        FROM audit_logs ORDER BY id
        """);
  }

  // ---------- services

  @Test
  void FRPROP03_aServiceStartsWithItsFirstPrice() throws Exception {
    api.post(services(), electricity(flat("2027-01-01", 2400)))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.name").value("Điện"))
        .andExpect(jsonPath("$.kind").value("METERED"))
        .andExpect(jsonPath("$.utility").value("ELECTRICITY"))
        .andExpect(jsonPath("$.unit").value("kWh"))
        .andExpect(jsonPath("$.active").value(true))
        .andExpect(jsonPath("$.currentPrice.effectiveFrom").value("2027-01-01"))
        .andExpect(jsonPath("$.currentPrice.model").value("FLAT"));

    assertThat(currentPrice()).isEqualTo(2400);
  }

  @Test
  void FRPROP03_aServiceIsNotSavedWithoutAValidPrice() throws Exception {
    expectInvalid(api.post(services(), electricity(null)), "price");
    expectInvalid(api.post(services(), electricity(flat("2027-01-01", null))), "price.unitPrice");
    expectInvalid(api.post(services(), electricity(flat("2027-01-01", -1))), "price.unitPrice");
    expectInvalid(api.post(services(), electricity(flat(null, 2400))), "price.effectiveFrom");

    assertThat(jdbc.queryForObject("SELECT count(*) FROM services", Integer.class)).isZero();
  }

  @ParameterizedTest
  @ValueSource(strings = {"FIXED", "PER_PERSON"})
  void FRPROP03_electricityIsAlwaysMetered(String kind) throws Exception {
    Map<String, Object> service = electricity(flat("2027-01-01", 2400));
    service.put("kind", kind);

    expectInvalid(api.post(services(), service), "kind");
  }

  @ParameterizedTest
  @ValueSource(strings = {"METERED", "PER_PERSON"})
  void FRPROP03_waterIsMeteredOrPaidPerPerson(String kind) throws Exception {
    Map<String, Object> service = water(flat("2027-01-01", 15000));
    service.put("kind", kind);

    api.post(services(), service).andExpect(status().isCreated());
  }

  @Test
  void FRPROP03_aNameIsUsedOncePerProperty() throws Exception {
    api.create(services(), water(flat("2027-01-01", 15000)));
    UUID electricity = api.create(services(), electricity(flat("2027-01-01", 2400)));

    expectInvalid(api.post(services(), water(flat("2027-01-01", 15000))), "name");
    expectInvalid(api.patch("/services/" + electricity, Map.of("name", " Nước ")), "name");
  }

  @Test
  void FRPROP03_aServiceIsRenamedOrStoppedButKeepsItsKind() throws Exception {
    UUID service = api.create(services(), water(flat("2027-01-01", 15000)));

    api.patch("/services/" + service, Map.of("name", "Nước máy"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name").value("Nước máy"))
        .andExpect(jsonPath("$.active").value(true));
    api.patch("/services/" + service, Map.of("active", false, "kind", "FIXED"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name").value("Nước máy"))
        .andExpect(jsonPath("$.active").value(false))
        .andExpect(jsonPath("$.kind").value("METERED"));

    // Still there, because old invoices refer to it
    api.get(services()).andExpect(jsonPath("$.total").value(1));
  }

  // ---------- price history

  @Test
  void BR06_theNewPriceCountsFromItsFirstDay() throws Exception {
    UUID service = api.create(services(), electricity(flat("2027-01-01", 2400)));
    api.post(prices(service), flat("2027-04-15", 2300)).andExpect(status().isCreated());

    clock.set(Instant.parse("2027-04-14T16:59:59Z")); // 23:59:59 on 14 April in Vietnam
    api = data.client(owner); // the old access token has expired
    assertThat(currentPrice()).isEqualTo(2400);
    clock.set(Instant.parse("2027-04-14T17:00:00Z"));
    assertThat(currentPrice()).isEqualTo(2300);
  }

  @Test
  void FRPROP03_theHistoryStartsWithTheNewestPrice() throws Exception {
    UUID service = api.create(services(), electricity(flat("2027-01-01", 2400)));
    api.create(prices(service), flat("2027-04-15", 2300));
    api.create(prices(service), flat("2027-02-01", 2350));

    api.get(prices(service))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.total").value(3))
        .andExpect(
            jsonPath("$.items[*].effectiveFrom")
                .value(contains("2027-04-15", "2027-02-01", "2027-01-01")));
  }

  @Test
  void FRPROP03_aServiceWhosePriceStartsLaterHasNoCurrentPrice() throws Exception {
    api.create(services(), electricity(flat("2027-03-02", 2400)));

    api.get(services()).andExpect(jsonPath("$.items[0].currentPrice").isEmpty());
  }

  @Test
  void BR21_oneDayHasOnePrice() throws Exception {
    UUID service = api.create(services(), electricity(flat("2027-01-01", 2400)));
    UUID other = api.create(prices(service), flat("2027-04-15", 2300));

    expectInvalid(api.post(prices(service), flat("2027-01-01", 2500)), "effectiveFrom");
    expectInvalid(
        api.patch("/prices/" + other, Map.of("effectiveFrom", "2027-01-01")), "effectiveFrom");
    List<Integer> statuses =
        Parallel.run(
            4,
            () ->
                api.post(prices(service), flat("2027-05-01", 2500))
                    .andReturn()
                    .getResponse()
                    .getStatus());

    assertThat(statuses).containsExactlyInAnyOrder(201, 400, 400, 400);
  }

  @Test
  void FRPROP03_unitPricesHaveAtMostTwoDecimals() throws Exception {
    UUID service = api.create(services(), electricity(flat("2027-01-01", 2400.55)));

    assertThat(currentPrice()).isEqualTo(2400.55);
    // numeric(12,2) would round it silently
    expectInvalid(api.post(prices(service), flat("2027-02-01", 2400.555)), "unitPrice");
  }

  @Test
  void FRPROP03_anUnusedPriceIsCorrectedOrDeleted() throws Exception {
    UUID service = api.create(services(), electricity(flat("2027-01-01", 2400)));
    UUID price = api.create(prices(service), flat("2027-04-15", 2300));

    api.patch("/prices/" + price, Map.of("unitPrice", 2350))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.effectiveFrom").value("2027-04-15"))
        .andExpect(jsonPath("$.unitPrice").value(2350.0));
    api.delete("/prices/" + price).andExpect(status().isNoContent());

    api.get(prices(service)).andExpect(jsonPath("$.total").value(1));
  }

  @ParameterizedTest
  @ValueSource(strings = {"ISSUED", "VOID"})
  void FRPROP03_aPriceOnAnIssuedInvoiceStays(String status) throws Exception {
    UUID service = data.electricity(property);
    UUID price = data.price(service, "2027-01-01", "2400");
    UUID contract = data.contract(owner, data.room(property, "P101"), "ACTIVE");
    data.invoiceWithPrice(owner, contract, price, status);
    String before = data.fingerprint();

    expectError(api.patch("/prices/" + price, Map.of("unitPrice", 2300)), 409, "PRICE_IN_USE");
    expectError(api.delete("/prices/" + price), 409, "PRICE_IN_USE");

    assertThat(data.fingerprint()).isEqualTo(before);
    // The way to change it: another line
    api.post(prices(service), flat("2027-04-15", 2300)).andExpect(status().isCreated());
  }

  @Test
  void FRPROP03_aPriceOnADraftCanStillBeCorrected() throws Exception {
    UUID price = data.price(data.electricity(property), "2027-01-01", "2400");
    UUID contract = data.contract(owner, data.room(property, "P101"), "ACTIVE");
    data.invoiceWithPrice(owner, contract, price, "DRAFT");

    api.patch("/prices/" + price, Map.of("unitPrice", 2300)).andExpect(status().isOk());
  }

  // ---------- tiers

  @Test
  void FRPROP04_electricityTiersAreStoredAsInAppendixE() throws Exception {
    UUID service = api.create(services(), electricity(tiered("2027-01-01", GOVERNMENT_TIERS)));

    api.get(prices(service))
        .andExpect(jsonPath("$.items[0].model").value("TIERED"))
        .andExpect(jsonPath("$.items[0].unitPrice").isEmpty())
        .andExpect(jsonPath("$.items[0].tiers.length()").value(5))
        .andExpect(jsonPath("$.items[0].tiers[0].upTo").value(100))
        .andExpect(jsonPath("$.items[0].tiers[0].price").value(1901))
        .andExpect(jsonPath("$.items[0].tiers[4].upTo").isEmpty())
        .andExpect(jsonPath("$.items[0].tiers[4].price").value(3844));
    assertThat(
            jdbc.queryForObject(
                """
                SELECT tiers = '[{"upTo": 100, "price": 1901}, {"upTo": 200, "price": 2289},
                                 {"upTo": 400, "price": 2894}, {"upTo": 700, "price": 3456},
                                 {"upTo": null, "price": 3844}]'::jsonb
                FROM service_prices
                """,
                Boolean.class))
        .isTrue();
  }

  private static Map<String, Object> tier(Object upTo, Object price) {
    return body("upTo", upTo, "price", price);
  }

  static Stream<List<Map<String, Object>>> brokenTiers() {
    return Stream.of(
        null,
        List.of(),
        List.of(tier(100, 1901)), // nobody knows the price from 101 kWh on
        List.of(tier(null, 1901), tier(null, 2289)),
        List.of(tier(200, 1901), tier(100, 2289), tier(null, 2894)),
        List.of(tier(100, 1901), tier(100, 2289), tier(null, 2894)),
        List.of(tier(0, 1901), tier(null, 2289)),
        List.of(tier(100, null), tier(null, 2289)),
        List.of(tier(100, -1), tier(null, 2289)),
        List.of(tier(100, 1901.555), tier(null, 2289)));
  }

  @ParameterizedTest
  @MethodSource("brokenTiers")
  void FRPROP04_brokenTiersAreRefused(List<Map<String, Object>> tiers) throws Exception {
    api.post(prices(data.electricity(property)), tiered("2027-01-01", tiers))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[0].field").value(containsString("tiers")));
  }

  @Test
  void FRPROP04_onlyElectricityHasTiers() throws Exception {
    expectInvalid(
        api.post(services(), water(tiered("2027-01-01", GOVERNMENT_TIERS))), "price.model");
    UUID water = api.create(services(), water(flat("2027-01-01", 15000)));
    expectInvalid(api.post(prices(water), tiered("2027-02-01", GOVERNMENT_TIERS)), "model");
  }

  @Test
  void FRPROP04_aPriceFollowsOneModelOnly() throws Exception {
    UUID service = data.electricity(property);
    Map<String, Object> flatWithTiers = flat("2027-01-01", 2400);
    flatWithTiers.put("tiers", GOVERNMENT_TIERS);
    Map<String, Object> tieredWithUnitPrice = tiered("2027-01-01", GOVERNMENT_TIERS);
    tieredWithUnitPrice.put("unitPrice", 2400);

    expectInvalid(api.post(prices(service), flatWithTiers), "tiers");
    expectInvalid(api.post(prices(service), tieredWithUnitPrice), "unitPrice");
  }

  @Test
  void FRPROP04_aPriceCanSwitchItsModel() throws Exception {
    UUID price = data.price(data.electricity(property), "2027-01-01", "2400");

    api.patch("/prices/" + price, Map.of("model", "TIERED", "tiers", GOVERNMENT_TIERS))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.unitPrice").isEmpty())
        .andExpect(jsonPath("$.tiers.length()").value(5));
    // The old amount is gone, so a new one is needed
    expectInvalid(api.patch("/prices/" + price, Map.of("model", "FLAT")), "unitPrice");
    api.patch("/prices/" + price, Map.of("model", "FLAT", "unitPrice", 2400))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.tiers").isEmpty());
  }

  // ---------- warning

  @ParameterizedTest
  @CsvSource({"2400, false", "2518, false", "2518.01, true", "2519, true"})
  void BR24_flatElectricityAboveTheThresholdIsSavedWithAWarning(String unitPrice, boolean warned)
      throws Exception {
    ResultActions saved =
        api.post(services(), electricity(flat("2027-01-01", unitPrice)))
            .andExpect(status().isCreated());

    if (warned) {
      saved.andExpect(jsonPath("$.currentPrice.warning").value(containsString("2.518")));
    } else {
      saved.andExpect(jsonPath("$.currentPrice.warning").isEmpty());
    }
  }

  @Test
  void BR24_waterAndTiersHaveNoWarning() throws Exception {
    api.post(services(), water(flat("2027-01-01", 15000)))
        .andExpect(jsonPath("$.currentPrice.warning").isEmpty());
    api.post(services(), electricity(tiered("2027-01-01", GOVERNMENT_TIERS)))
        .andExpect(jsonPath("$.currentPrice.warning").isEmpty());
  }

  // ---------- audit

  @Test
  void FRAUD01_everyPriceChangeLeavesOneLine() throws Exception {
    UUID service = api.create(services(), electricity(flat("2027-01-01", 2400)));
    assertThat(auditLog()).as("the first price changes nothing").isEmpty();

    UUID price = api.create(prices(service), flat("2027-04-15", 2300));
    api.patch("/prices/" + price, Map.of("unitPrice", 2350)).andExpect(status().isOk());
    api.delete("/prices/" + price).andExpect(status().isNoContent());

    List<Map<String, Object>> log = auditLog();
    assertThat(log)
        .extracting(line -> line.get("action"))
        .containsExactly("PRICE_ADDED", "PRICE_CHANGED", "PRICE_DELETED");
    assertThat(log)
        .allSatisfy(line -> {
          assertThat(line)
              .containsEntry("owner_id", owner.id())
              .containsEntry("actor_type", "USER")
              .containsEntry("actor_id", owner.id())
              .containsEntry("entity_type", "SERVICE")
              .containsEntry("entity_id", service);
          assertThat((String) line.get("trace_id")).matches("[0-9a-f]{32}");
          assertThat(line.get("created_at")).hasToString("2027-03-01 01:00:00.0");
        });
    assertThat(log.get(0).get("before_data")).isNull();
    assertThat((String) log.get(0).get("after_data")).contains("2300").contains("2027-04-15");
    assertThat((String) log.get(1).get("before_data")).contains("2300");
    assertThat((String) log.get(1).get("after_data")).contains("2350");
    assertThat((String) log.get(2).get("before_data")).contains("2350");
    assertThat(log.get(2).get("after_data")).isNull();
  }

  @Test
  void FRAUD01_aRefusedChangeLeavesNoLine() throws Exception {
    UUID service = api.create(services(), electricity(flat("2027-01-01", 2400)));

    expectInvalid(api.post(prices(service), flat("2027-01-01", 2300)), "effectiveFrom");

    assertThat(auditLog()).isEmpty();
  }

  @Test
  void FRAUTH04_theListsShowOnlyOneProperty() throws Exception {
    UUID mine = data.electricity(property);
    data.electricity(data.property(owner));
    data.electricity(data.property(data.owner()));

    List<String> ids = new ArrayList<>(ApiClient.read(api.get(services()), "$.items[*].id"));

    assertThat(ids).isEqualTo(Arrays.asList(mine.toString()));
  }
}
