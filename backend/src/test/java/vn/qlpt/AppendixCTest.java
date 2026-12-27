package vn.qlpt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static vn.qlpt.Requests.body;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Phase P2 is done when the catalog of SRS appendix C can be created through the API alone. The
 * prices are those of the example in SRS 4.8.
 */
@IntegrationTest
class AppendixCTest {

  private static final String PASSWORD = "mat-khau-mau";

  @Autowired MockMvc mvc;
  @Autowired TestData data;

  private ApiClient register(String email) throws Exception {
    mvc.perform(
            Requests.post(
                "/auth/register",
                Map.of("fullName", "Chủ trọ mẫu", "email", email, "password", PASSWORD)))
        .andExpect(status().isCreated());
    return new ApiClient(mvc, data.login(email, PASSWORD).accessToken());
  }

  private static void rooms(ApiClient owner, UUID property, int first, int last, long rent)
      throws Exception {
    List<String> codes = IntStream.rangeClosed(first, last).mapToObj(n -> "P" + n).toList();
    owner
        .post(
            "/properties/" + property + "/rooms",
            body("codes", codes, "floor", first / 100, "baseRent", rent))
        .andExpect(status().isCreated());
  }

  private static UUID service(
      ApiClient owner,
      UUID property,
      String name,
      String kind,
      String utility,
      String unit,
      int price)
      throws Exception {
    return owner.create(
        "/properties/" + property + "/services",
        body(
            "name", name,
            "kind", kind,
            "utility", utility,
            "unit", unit,
            "price", body("effectiveFrom", "2027-01-01", "model", "FLAT", "unitPrice", price)));
  }

  @Test
  void P2_theCatalogOfAppendixCIsCreatedThroughTheApi() throws Exception {
    ApiClient owner = register("chutro@example.com");
    UUID account =
        owner.create(
            "/bank-accounts",
            Map.of(
                "bankBin",
                "970436",
                "accountNumber",
                "0123456789",
                "accountHolder",
                "CHU TRO MAU"));
    UUID hoaMai =
        owner.create(
            "/properties",
            body(
                "name",
                "Hoa Mai",
                "address",
                "1 Đường Thử",
                "billingDay",
                1,
                "dueDays",
                5,
                "bankAccountId",
                account));
    rooms(owner, hoaMai, 101, 106, 2500000);
    rooms(owner, hoaMai, 201, 205, 2000000);
    rooms(owner, hoaMai, 206, 206, 3000000);
    service(owner, hoaMai, "Điện", "METERED", "ELECTRICITY", "kWh", 2400);
    service(owner, hoaMai, "Nước", "METERED", "WATER", "m³", 15000);
    service(owner, hoaMai, "Rác", "FIXED", null, "tháng", 30000);
    service(owner, hoaMai, "Internet", "FIXED", null, "tháng", 100000);
    service(owner, hoaMai, "Gửi xe", "FIXED", null, "xe", 80000);
    service(owner, hoaMai, "Vệ sinh", "PER_PERSON", null, "người", 20000);
    for (int i = 1; i <= 10; i++) {
      owner.create(
          "/tenants",
          Map.of(
              "fullName", "Người thuê %02d".formatted(i),
              "email", "nguoithue%02d@example.com".formatted(i)));
    }
    ApiClient second = register("chutro2@example.com");
    UUID binhAn = second.create("/properties", Map.of("name", "Bình An", "address", "2 Đường Thử"));
    rooms(second, binhAn, 101, 102, 2000000);

    owner.get("/properties").andExpect(jsonPath("$.total").value(1));
    owner.get("/properties/" + hoaMai + "/rooms").andExpect(jsonPath("$.total").value(12));
    owner.get("/tenants").andExpect(jsonPath("$.total").value(10));
    List<Number> prices =
        ApiClient.read(
            owner.get("/properties/" + hoaMai + "/services"), "$.items[*].currentPrice.unitPrice");
    assertThat(prices)
        .extracting(Number::intValue)
        .containsExactlyInAnyOrder(2400, 15000, 30000, 100000, 80000, 20000);
    second.get("/properties/" + binhAn + "/rooms").andExpect(jsonPath("$.total").value(2));
    second.get("/tenants").andExpect(jsonPath("$.total").value(0));
  }
}
