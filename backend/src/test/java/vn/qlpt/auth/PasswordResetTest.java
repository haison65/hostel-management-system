package vn.qlpt.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static vn.qlpt.Requests.post;
import static vn.qlpt.TestData.PASSWORD;

import java.sql.Timestamp;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import vn.qlpt.IntegrationTest;
import vn.qlpt.Overlap;
import vn.qlpt.TestClock;
import vn.qlpt.TestData;
import vn.qlpt.TestData.Account;
import vn.qlpt.TestData.Session;

@IntegrationTest
class PasswordResetTest {

  private static final String NEW_PASSWORD = "mat-khau-moi";

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired TestData data;
  @Autowired TestClock clock;
  @Autowired Overlap overlap;

  private MockHttpServletResponse forgot(String email) throws Exception {
    return mvc.perform(post("/auth/forgot-password", Map.of("email", email)))
        .andExpect(status().isNoContent())
        .andReturn()
        .getResponse();
  }

  private String resetToken(Account account) throws Exception {
    forgot(account.email());
    return data.emailedToken(account.email());
  }

  private ResultActions reset(String token, String password) throws Exception {
    return mvc.perform(post("/auth/reset-password", Map.of("token", token, "password", password)));
  }

  private ResultActions login(Account account, String password) throws Exception {
    return mvc.perform(post("/auth/login", Map.of("email", account.email(), "password", password)));
  }

  private static void expectTokenInvalid(ResultActions result) throws Exception {
    result.andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("TOKEN_INVALID"));
  }

  @Test
  void FRAUTH05_answerDoesNotTellWhetherTheEmailExists() throws Exception {
    MockHttpServletResponse known = forgot(data.owner().email());
    MockHttpServletResponse unknown = forgot("khong-co@example.com");

    assertThat(unknown.getContentAsString()).isEqualTo(known.getContentAsString()).isEmpty();
    assertThat(unknown.getHeaderNames()).isEqualTo(known.getHeaderNames());
    assertThat(jdbc.queryForList("SELECT kind FROM notifications", String.class))
        .containsExactly("PASSWORD_RESET");
  }

  @Test
  void FRAUTH05_newPasswordReplacesTheOldOne() throws Exception {
    Account owner = data.owner();

    reset(resetToken(owner), NEW_PASSWORD).andExpect(status().isNoContent());

    login(owner, PASSWORD).andExpect(status().isUnauthorized());
    login(owner, NEW_PASSWORD).andExpect(status().isOk());
  }

  @Test
  void FRAUTH05_resetEndsEverySessionOfThatUserOnly() throws Exception {
    Account owner = data.owner();
    List<Session> sessions = List.of(data.login(owner), data.login(owner));
    Session someoneElse = data.login(data.owner());

    reset(resetToken(owner), NEW_PASSWORD).andExpect(status().isNoContent());

    for (Session session : sessions) {
      mvc.perform(post("/auth/refresh", Map.of()).cookie(session.refreshCookie()))
          .andExpect(status().isUnauthorized());
    }
    mvc.perform(post("/auth/refresh", Map.of()).cookie(someoneElse.refreshCookie()))
        .andExpect(status().isOk());
  }

  @Test
  void FRAUTH05_loginWithTheOldPasswordDuringAResetOpensNoSession() throws Exception {
    Account owner = data.owner();

    int status =
        overlap.during(
            () ->
                jdbc.update("UPDATE users SET password_hash = 'changed' WHERE id = ?", owner.id()),
            () -> {},
            () -> login(owner, PASSWORD).andReturn().getResponse().getStatus());

    assertThat(status).isEqualTo(401);
    assertThat(jdbc.queryForObject("SELECT count(*) FROM refresh_tokens", Integer.class)).isZero();
  }

  @Test
  void FRAUTH05_refreshDuringAResetOpensNoSession() throws Exception {
    Account owner = data.owner();
    Session session = data.login(owner);

    int status =
        overlap.during(
            () ->
                jdbc.update("UPDATE users SET password_hash = 'changed' WHERE id = ?", owner.id()),
            () ->
                jdbc.update(
                    "UPDATE refresh_tokens SET revoked_at = now() WHERE user_id = ?", owner.id()),
            () ->
                mvc.perform(post("/auth/refresh", Map.of()).cookie(session.refreshCookie()))
                    .andReturn()
                    .getResponse()
                    .getStatus());

    assertThat(status).isEqualTo(401);
    assertThat(jdbc.queryForObject("SELECT count(*) FROM refresh_tokens", Integer.class))
        .isEqualTo(1);
  }

  /** A new link cancels the old one, also when the old one is being used. */
  @Test
  void FRAUTH05_newLinkWinsOverAResetAtTheSameMoment() throws Exception {
    Account owner = data.owner();
    String token = resetToken(owner);

    int status =
        overlap.during(
            () -> jdbc.queryForList("SELECT id FROM users WHERE id = ? FOR UPDATE", owner.id()),
            () ->
                jdbc.update(
                    "UPDATE one_time_tokens SET expires_at = ? WHERE user_id = ?",
                    Timestamp.from(clock.instant()),
                    owner.id()),
            () -> reset(token, NEW_PASSWORD).andReturn().getResponse().getStatus());

    assertThat(status).isEqualTo(400);
  }

  @Test
  void FRAUTH05_linkWorksOnce() throws Exception {
    String token = resetToken(data.owner());
    reset(token, NEW_PASSWORD).andExpect(status().isNoContent());

    expectTokenInvalid(reset(token, "mat-khau-khac"));
  }

  @Test
  void FRAUTH05_linkWorksUntilJustBeforeThirtyMinutes() throws Exception {
    String token = resetToken(data.owner());

    clock.advance(Duration.ofMinutes(30).minusSeconds(1));

    reset(token, NEW_PASSWORD).andExpect(status().isNoContent());
  }

  @Test
  void FRAUTH05_linkExpiresAfterThirtyMinutes() throws Exception {
    Account owner = data.owner();
    String token = resetToken(owner);

    clock.advance(Duration.ofMinutes(30));

    expectTokenInvalid(reset(token, NEW_PASSWORD));
    login(owner, PASSWORD).andExpect(status().isOk());
  }

  @Test
  void FRAUTH05_newLinkCancelsTheOldOne() throws Exception {
    Account owner = data.owner();
    String old = resetToken(owner);
    clock.advance(Duration.ofMinutes(1));
    String current = resetToken(owner);

    expectTokenInvalid(reset(old, NEW_PASSWORD));
    reset(current, NEW_PASSWORD).andExpect(status().isNoContent());
  }

  @Test
  void FRAUTH05_shortPasswordDoesNotUseUpTheLink() throws Exception {
    String token = resetToken(data.owner());

    reset(token, "a".repeat(9))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[0].field").value("password"));

    reset(token, NEW_PASSWORD).andExpect(status().isNoContent());
  }

  @Test
  void FRAUTH05_inviteTokenCannotResetAPassword() throws Exception {
    Account owner = data.owner();
    var profile = data.profile(owner, "nguoithue01@example.com");
    mvc.perform(
            post("/tenants/" + profile + "/invite", Map.of())
                .with(vn.qlpt.Requests.bearer(data.login(owner).accessToken())))
        .andExpect(status().isNoContent());

    expectTokenInvalid(reset(data.emailedToken("nguoithue01@example.com"), NEW_PASSWORD));
  }

  @Test
  void FRAUTH05_lockedAccountGetsNoLink() throws Exception {
    Account owner = data.owner();
    jdbc.update("UPDATE users SET status = 'LOCKED' WHERE id = ?", owner.id());

    forgot(owner.email());

    assertThat(jdbc.queryForObject("SELECT count(*) FROM notifications", Integer.class)).isZero();
  }

  @Test
  void FRAUTH05_resetLiftsTheLoginBlock() throws Exception {
    Account owner = data.owner();
    for (int i = 0; i < 5; i++) {
      login(owner, "sai-mat-khau").andExpect(status().isUnauthorized());
    }
    login(owner, PASSWORD).andExpect(status().isTooManyRequests());

    reset(resetToken(owner), NEW_PASSWORD).andExpect(status().isNoContent());

    login(owner, NEW_PASSWORD).andExpect(status().isOk());
  }
}
