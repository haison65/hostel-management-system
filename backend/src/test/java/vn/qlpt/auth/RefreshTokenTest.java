package vn.qlpt.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static vn.qlpt.Requests.bearer;
import static vn.qlpt.Requests.get;
import static vn.qlpt.Requests.post;

import jakarta.servlet.http.Cookie;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import vn.qlpt.IntegrationTest;
import vn.qlpt.Parallel;
import vn.qlpt.TestClock;
import vn.qlpt.TestData;
import vn.qlpt.TestData.Account;
import vn.qlpt.TestData.Session;

@IntegrationTest
class RefreshTokenTest {

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired TestData data;
  @Autowired TestClock clock;

  private ResultActions refresh(Cookie cookie) throws Exception {
    return mvc.perform(post("/auth/refresh", Map.of()).cookie(cookie));
  }

  private Session refreshed(Session session) throws Exception {
    return TestData.session(
        refresh(session.refreshCookie()).andExpect(status().isOk()).andReturn().getResponse());
  }

  private void expectRejected(Session session) throws Exception {
    refresh(session.refreshCookie())
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
  }

  @Test
  void FRAUTH02_refreshGivesNewTokens() throws Exception {
    Session first = data.login(data.owner());
    clock.advance(Duration.ofMinutes(20));

    Session second = refreshed(first);

    assertThat(second.refreshCookie().getValue()).isNotEqualTo(first.refreshCookie().getValue());
    mvc.perform(get("/me").with(bearer(second.accessToken()))).andExpect(status().isOk());
  }

  @Test
  void AT02_reusedTokenRevokesTheWholeChain() throws Exception {
    Account owner = data.owner();
    Session otherDevice = data.login(owner);
    Session first = data.login(owner);
    Session second = refreshed(first);
    Session third = refreshed(second);

    expectRejected(first);

    expectRejected(third);
    refreshed(otherDevice);
    assertThat(
            jdbc.queryForList(
                """
                SELECT count(*) || ' tokens, ' || count(revoked_at) || ' revoked'
                FROM refresh_tokens GROUP BY family_id ORDER BY 1
                """,
                String.class))
        .containsExactly("2 tokens, 0 revoked", "3 tokens, 3 revoked");
  }

  @Test
  void AT02_parallelReuseLeavesNoWorkingToken() throws Exception {
    Session session = data.login(data.owner());

    List<MockHttpServletResponse> responses =
        Parallel.run(10, () -> refresh(session.refreshCookie()).andReturn().getResponse());

    assertThat(responses).filteredOn(r -> r.getStatus() == 200).hasSize(1);
    assertThat(responses).filteredOn(r -> r.getStatus() == 401).hasSize(9);
    for (MockHttpServletResponse response : responses) {
      if (response.getStatus() == 200) {
        expectRejected(TestData.session(response));
      }
    }
  }

  @Test
  void FRAUTH02_refreshTokenLivesThirtyDays() throws Exception {
    Session used = data.login(data.owner());
    Session forgotten = data.login(data.owner());

    clock.advance(Duration.ofDays(30).minusSeconds(1));
    refreshed(used);

    clock.advance(Duration.ofSeconds(1));
    expectRejected(forgotten);
  }

  @Test
  void FRAUTH02_missingOrUnknownCookieIsRejected() throws Exception {
    mvc.perform(post("/auth/refresh", Map.of()))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    refresh(new Cookie("refresh_token", "bia-dat"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
  }

  @Test
  void FRAUTH02_lockedAccountCannotRefresh() throws Exception {
    Account owner = data.owner();
    Session session = data.login(owner);
    jdbc.update("UPDATE users SET status = 'LOCKED' WHERE id = ?", owner.id());

    expectRejected(session);
  }

  @Test
  void FRAUTH02_logoutRevokesOnlyTheCurrentChain() throws Exception {
    Account owner = data.owner();
    Session otherDevice = data.login(owner);
    Session current = refreshed(data.login(owner));

    var response =
        mvc.perform(
                post("/auth/logout", Map.of())
                    .cookie(current.refreshCookie())
                    .with(bearer(current.accessToken())))
            .andExpect(status().isNoContent())
            .andReturn()
            .getResponse();

    assertThat(response.getHeader(HttpHeaders.SET_COOKIE))
        .startsWith("refresh_token=;")
        .contains("; Max-Age=0", "; Path=/api/v1/auth");
    expectRejected(current);
    refreshed(otherDevice);
  }

  @Test
  void FRAUTH02_logoutCannotEndTheSessionOfSomeoneElse() throws Exception {
    Session victim = data.login(data.owner());
    Session attacker = data.login(data.owner());

    mvc.perform(
            post("/auth/logout", Map.of())
                .cookie(victim.refreshCookie())
                .with(bearer(attacker.accessToken())))
        .andExpect(status().isNoContent());

    refreshed(victim);
  }
}
