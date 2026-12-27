package vn.qlpt.auth;

import static java.util.Map.entry;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static vn.qlpt.Requests.bearer;
import static vn.qlpt.Requests.body;
import static vn.qlpt.Requests.send;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import vn.qlpt.IntegrationTest;
import vn.qlpt.TestData;
import vn.qlpt.TestData.Account;

/**
 * AT-01, NFR-SEC-02 and NFR-SEC-03 for every endpoint, including those of later phases: the list of
 * endpoints comes from the running application. An endpoint with an id in its path needs one line
 * in {@link #CASES}; without it the test fails.
 */
@IntegrationTest
class DataIsolationTest {

  /** Owner A has data. Owner B and another tenant of owner A must not reach it. */
  record World(
      Account ownerA,
      Account ownerB,
      Account otherTenant,
      UUID profileOfA,
      UUID property,
      UUID room,
      UUID service,
      UUID price,
      UUID bankAccount) {}

  /** Who may use the endpoint, which ids of owner A go into the path, and a valid body. */
  record Case(
      Function<World, Account> rightfulUser, Function<World, Object[]> ids, Map<String, ?> body) {}

  /** An endpoint of owners with one id in its path. */
  private static Case ofOwner(Function<World, UUID> id, Map<String, ?> body) {
    return new Case(World::ownerA, w -> new Object[] {id.apply(w)}, body);
  }

  private static final Map<String, ?> NO_BODY = Map.of();

  private static final Map<String, ?> PRICE =
      Map.of("effectiveFrom", "2027-04-15", "model", "FLAT", "unitPrice", 2300);

  private static final Map<String, Case> CASES =
      Map.ofEntries(
          entry("GET /api/v1/properties/{id}", ofOwner(World::property, NO_BODY)),
          entry("PATCH /api/v1/properties/{id}", ofOwner(World::property, Map.of("name", "Mới"))),
          entry("POST /api/v1/properties/{id}/archive", ofOwner(World::property, NO_BODY)),
          entry("GET /api/v1/properties/{id}/rooms", ofOwner(World::property, NO_BODY)),
          entry(
              "POST /api/v1/properties/{id}/rooms",
              ofOwner(World::property, Map.of("codes", List.of("P999"), "baseRent", 2500000))),
          entry("PATCH /api/v1/rooms/{id}", ofOwner(World::room, Map.of("baseRent", 1))),
          entry("GET /api/v1/properties/{id}/services", ofOwner(World::property, NO_BODY)),
          entry(
              "POST /api/v1/properties/{id}/services",
              ofOwner(
                  World::property,
                  body("name", "Rác", "kind", "FIXED", "unit", "tháng", "price", PRICE))),
          entry("PATCH /api/v1/services/{id}", ofOwner(World::service, Map.of("active", false))),
          entry("GET /api/v1/services/{id}/prices", ofOwner(World::service, NO_BODY)),
          entry("POST /api/v1/services/{id}/prices", ofOwner(World::service, PRICE)),
          entry("PATCH /api/v1/prices/{id}", ofOwner(World::price, Map.of("unitPrice", 1))),
          entry("DELETE /api/v1/prices/{id}", ofOwner(World::price, NO_BODY)),
          entry(
              "PATCH /api/v1/bank-accounts/{id}",
              ofOwner(World::bankAccount, Map.of("active", false))),
          entry(
              "POST /api/v1/bank-accounts/{id}/rotate-secret",
              ofOwner(World::bankAccount, NO_BODY)),
          entry("GET /api/v1/tenants/{id}", ofOwner(World::profileOfA, NO_BODY)),
          entry(
              "PATCH /api/v1/tenants/{id}",
              ofOwner(World::profileOfA, Map.of("fullName", "Người khác"))),
          entry("POST /api/v1/tenants/{id}/invite", ofOwner(World::profileOfA, NO_BODY)));

  /** SRS 7.2: open to everyone. The SePay webhook joins them in P6. */
  private static final List<String> PUBLIC =
      List.of(
          "POST /api/v1/auth/register",
          "POST /api/v1/auth/login",
          "POST /api/v1/auth/accept-invite",
          "POST /api/v1/auth/forgot-password",
          "POST /api/v1/auth/reset-password");

  @Autowired MockMvc mvc;
  @Autowired TestData data;
  @Autowired RequestMappingHandlerMapping requestMappingHandlerMapping;

  private World world() {
    Account ownerA = data.owner();
    Account otherTenant = data.tenant();
    data.link(data.profile(ownerA, otherTenant.email()), otherTenant);
    UUID property = data.property(ownerA);
    UUID service = data.electricity(property);
    return new World(
        ownerA,
        data.owner(),
        otherTenant,
        data.profile(ownerA, "nguoithue01@example.com"),
        property,
        data.room(property, "P101"),
        service,
        data.price(service, "2027-01-01", "2400"),
        data.bankAccount(ownerA));
  }

  /** For example "POST /api/v1/tenants/{id}/invite". */
  private Stream<String> endpoints() {
    return requestMappingHandlerMapping.getHandlerMethods().keySet().stream()
        .flatMap(info ->
            info.getMethodsCondition().getMethods().stream()
                .flatMap(
                    method -> info.getPatternValues().stream().map(path -> method + " " + path)))
        .filter(endpoint -> endpoint.contains(" /api/v1/"))
        .sorted();
  }

  private static MockHttpServletRequestBuilder request(
      String endpoint, Map<String, ?> body, Object... ids) {
    String[] parts = endpoint.split(" ");
    return send(HttpMethod.valueOf(parts[0]), parts[1], body, ids);
  }

  private static Object[] randomIds(String endpoint) {
    return Stream.generate(UUID::randomUUID)
        .limit(endpoint.chars().filter(c -> c == '{').count())
        .toArray();
  }

  @Test
  void everyEndpointIsFound() {
    assertThat(endpoints())
        .containsAll(PUBLIC)
        .containsAll(CASES.keySet())
        .contains("GET /api/v1/me", "POST /api/v1/auth/refresh", "POST /api/v1/auth/logout");
  }

  @TestFactory
  Stream<DynamicTest> NFRSEC02_onlyPublicEndpointsAnswerWithoutAToken() {
    return endpoints()
        .map(endpoint ->
            DynamicTest.dynamicTest(
                endpoint,
                () -> {
                  int status =
                      mvc.perform(request(endpoint, Map.of(), randomIds(endpoint)))
                          .andReturn()
                          .getResponse()
                          .getStatus();
                  // The empty body is invalid, so an open endpoint answers 400
                  assertThat(status).isEqualTo(PUBLIC.contains(endpoint) ? 400 : 401);
                }));
  }

  @TestFactory
  Stream<DynamicTest> AT01_dataOfOthersLooksMissing() {
    return endpoints()
        .filter(endpoint -> endpoint.contains("{"))
        .map(endpoint -> DynamicTest.dynamicTest(endpoint, () -> checkIsolation(endpoint)));
  }

  private void checkIsolation(String endpoint) throws Exception {
    Case test = CASES.get(endpoint);
    assertThat(test).as("CASES has no line for %s", endpoint).isNotNull();
    World world = world();
    Object[] ids = test.ids().apply(world);
    String rightful = data.login(test.rightfulUser().apply(world)).accessToken();
    List<String> strangers =
        List.of(
            data.login(world.ownerB()).accessToken(),
            data.login(world.otherTenant()).accessToken());
    String before = data.fingerprint();

    String missing = notFound(request(endpoint, test.body(), randomIds(endpoint)), rightful);
    for (String stranger : strangers) {
      assertThat(notFound(request(endpoint, test.body(), ids), stranger)).isEqualTo(missing);
    }

    assertThat(data.fingerprint()).isEqualTo(before);
    // The same request from the right person works, so the 404 above was about ownership
    mvc.perform(request(endpoint, test.body(), ids).with(bearer(rightful)))
        .andExpect(status().is2xxSuccessful());
  }

  /** Expects 404 and returns the body without the parts that differ in every answer. */
  private String notFound(MockHttpServletRequestBuilder request, String token) throws Exception {
    return mvc.perform(request.with(bearer(token)))
        .andExpect(status().isNotFound())
        .andReturn()
        .getResponse()
        .getContentAsString()
        .replaceAll("[0-9a-f]{32}|[0-9a-f-]{36}", "*");
  }
}
