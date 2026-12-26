package vn.qlpt.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static vn.qlpt.Requests.bearer;
import static vn.qlpt.Requests.from;
import static vn.qlpt.Requests.get;
import static vn.qlpt.Requests.post;
import static vn.qlpt.TestData.PASSWORD;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import vn.qlpt.IntegrationTest;
import vn.qlpt.Parallel;
import vn.qlpt.TestClock;
import vn.qlpt.TestData;
import vn.qlpt.TestData.Account;
import vn.qlpt.TestData.Session;

@IntegrationTest
class LoginTest {

  private static final String HOME = "203.0.113.10";
  private static final String ELSEWHERE = "203.0.113.20";

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired TestData data;
  @Autowired TestClock clock;

  private ResultActions login(String email, String password, String ip) throws Exception {
    return mvc.perform(
        post("/auth/login", Map.of("email", email, "password", password)).with(from(ip)));
  }

  private void fail(Account account, int times) throws Exception {
    for (int i = 0; i < times; i++) {
      login(account.email(), "sai-mat-khau", HOME)
          .andExpect(status().isUnauthorized())
          .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
    }
  }

  @Test
  void FRAUTH02_accessTokenOpensTheAccountOfTheUser() throws Exception {
    Account owner = data.owner();
    data.owner();

    mvc.perform(get("/me").with(bearer(data.login(owner).accessToken())))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(owner.id().toString()))
        .andExpect(jsonPath("$.email").value(owner.email()))
        .andExpect(jsonPath("$.fullName").value("Người dùng thử"))
        .andExpect(jsonPath("$.role").value("OWNER"))
        .andExpect(jsonPath("$.length()").value(4));
  }

  @Test
  void FRAUTH02_accessTokenLivesFifteenMinutes() throws Exception {
    Session session = data.login(data.owner());

    clock.advance(Duration.ofMinutes(15).minusSeconds(1));
    mvc.perform(get("/me").with(bearer(session.accessToken()))).andExpect(status().isOk());

    clock.advance(Duration.ofSeconds(2));
    mvc.perform(get("/me").with(bearer(session.accessToken())))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
  }

  @Test
  void NFRSEC05_refreshTokenIsInAProtectedCookieAndNotInTheBody() throws Exception {
    Account owner = data.owner();

    var response =
        login(owner.email(), PASSWORD, HOME).andExpect(status().isOk()).andReturn().getResponse();

    assertThat(response.getHeader(HttpHeaders.SET_COOKIE))
        .startsWith("refresh_token=")
        .contains("; HttpOnly", "; Secure", "; SameSite=Strict", "; Path=/api/v1/auth")
        .contains("; Max-Age=2592000"); // 30 days
    assertThat(response.getContentAsString())
        .doesNotContain(response.getCookie("refresh_token").getValue());
  }

  @Test
  void FRAUTH02_databaseHoldsOnlyTheHashOfTheRefreshToken() throws Exception {
    Session session = data.login(data.owner());

    assertThat(jdbc.queryForList("SELECT t::text FROM refresh_tokens t", String.class))
        .singleElement()
        .asString()
        .doesNotContain(session.refreshCookie().getValue());
  }

  @Test
  void FRAUTH02_emailIsMatchedIgnoringCase() throws Exception {
    login(data.owner().email().toUpperCase(), PASSWORD, HOME).andExpect(status().isOk());
  }

  @Test
  void FRAUTH02_unknownEmailLooksLikeAWrongPassword() throws Exception {
    String wrongPassword =
        login(data.owner().email(), "sai-mat-khau", HOME)
            .andExpect(status().isUnauthorized())
            .andReturn()
            .getResponse()
            .getContentAsString();
    String unknownEmail =
        login("khong-co@example.com", "sai-mat-khau", HOME)
            .andExpect(status().isUnauthorized())
            .andReturn()
            .getResponse()
            .getContentAsString();

    assertThat(unknownEmail.replaceAll("[0-9a-f]{32}", ""))
        .isEqualTo(wrongPassword.replaceAll("[0-9a-f]{32}", ""))
        .contains("INVALID_CREDENTIALS");
  }

  @Test
  void FRAUTH02_lockedAccountCannotLogIn() throws Exception {
    Account owner = data.owner();
    jdbc.update("UPDATE users SET status = 'LOCKED' WHERE id = ?", owner.id());

    login(owner.email(), PASSWORD, HOME)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
  }

  @Test
  void FRAUTH02_fiveFailuresBlockEmailAndIpForFifteenMinutes() throws Exception {
    Account owner = data.owner();
    fail(owner, 5);

    login(owner.email(), PASSWORD, HOME)
        .andExpect(status().isTooManyRequests())
        .andExpect(jsonPath("$.code").value("TOO_MANY_ATTEMPTS"));
    clock.advance(Duration.ofMinutes(15).minusSeconds(1));
    login(owner.email(), PASSWORD, HOME).andExpect(status().isTooManyRequests());

    clock.advance(Duration.ofSeconds(1));
    login(owner.email(), PASSWORD, HOME).andExpect(status().isOk());
  }

  @Test
  void FRAUTH02_blockStartsAtTheFifthFailure() throws Exception {
    Account owner = data.owner();
    fail(owner, 4);
    clock.advance(Duration.ofMinutes(14));
    fail(owner, 1);

    clock.advance(Duration.ofMinutes(14));

    login(owner.email(), PASSWORD, HOME).andExpect(status().isTooManyRequests());
  }

  @Test
  void FRAUTH02_blockCoversOnlyThatPairOfEmailAndIp() throws Exception {
    Account blocked = data.owner();
    fail(blocked, 5);

    login(blocked.email(), PASSWORD, ELSEWHERE).andExpect(status().isOk());
    login(data.owner().email(), PASSWORD, HOME).andExpect(status().isOk());
    login(blocked.email().toUpperCase(), PASSWORD, HOME).andExpect(status().isTooManyRequests());
  }

  @Test
  void FRAUTH02_failuresOlderThanFifteenMinutesAreForgotten() throws Exception {
    Account owner = data.owner();
    fail(owner, 4);

    clock.advance(Duration.ofMinutes(15));
    fail(owner, 4);

    login(owner.email(), PASSWORD, HOME).andExpect(status().isOk());
  }

  @Test
  void FRAUTH02_successClearsEarlierFailures() throws Exception {
    Account owner = data.owner();
    fail(owner, 4);
    login(owner.email(), PASSWORD, HOME).andExpect(status().isOk());

    fail(owner, 4);

    login(owner.email(), PASSWORD, HOME).andExpect(status().isOk());
  }

  @Test
  void FRAUTH02_parallelGuessesDoNotGetMoreThanFiveTries() throws Exception {
    Account owner = data.owner();

    List<Integer> statuses =
        Parallel.run(
            20,
            () -> login(owner.email(), "sai-mat-khau", HOME).andReturn().getResponse().getStatus());

    assertThat(statuses).filteredOn(s -> s == 401).hasSize(5);
    assertThat(statuses).filteredOn(s -> s == 429).hasSize(15);
  }
}
