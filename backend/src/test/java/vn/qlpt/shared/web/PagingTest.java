package vn.qlpt.shared.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static vn.qlpt.ApiClient.expectInvalid;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import vn.qlpt.ApiClient;
import vn.qlpt.IntegrationTest;
import vn.qlpt.TestData;
import vn.qlpt.TestData.Account;

/** SRS 7.1, tried on the list of tenants. */
@IntegrationTest
class PagingTest {

  @Autowired TestData data;

  private ApiClient api;

  @BeforeEach
  void aListOf45() throws Exception {
    Account owner = data.owner();
    for (int i = 0; i < 45; i++) {
      data.profile(owner, null);
    }
    api = data.client(owner);
  }

  @Test
  void aPageHas20ItemsUnlessAskedOtherwise() throws Exception {
    api.get("/tenants")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items.length()").value(20))
        .andExpect(jsonPath("$.page").value(0))
        .andExpect(jsonPath("$.size").value(20))
        .andExpect(jsonPath("$.total").value(45));
    api.get("/tenants?page=1&size=30")
        .andExpect(jsonPath("$.items.length()").value(15))
        .andExpect(jsonPath("$.page").value(1))
        .andExpect(jsonPath("$.size").value(30))
        .andExpect(jsonPath("$.total").value(45));
  }

  /** All 45 have the same name, so the order needs something that is unique. */
  @Test
  void thePagesTogetherShowEveryItemOnce() throws Exception {
    Set<String> seen = new HashSet<>();
    for (int page = 0; page < 5; page++) {
      List<String> ids = ApiClient.read(api.get("/tenants?size=10&page=" + page), "$.items[*].id");
      seen.addAll(ids);
    }

    assertThat(seen).hasSize(45);
  }

  @ParameterizedTest
  @CsvSource({"size, 101", "size, 0", "page, -1", "page, abc"})
  void impossiblePagesAreRefused(String parameter, String value) throws Exception {
    expectInvalid(api.get("/tenants?" + parameter + "=" + value), parameter)
        // Not the Java error message
        .andExpect(
            jsonPath("$.errors[0].message")
                .value(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("java"))));
  }
}
