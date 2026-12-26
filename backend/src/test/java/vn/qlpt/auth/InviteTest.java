package vn.qlpt.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static vn.qlpt.Requests.bearer;
import static vn.qlpt.Requests.post;

import java.sql.Timestamp;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import vn.qlpt.IntegrationTest;
import vn.qlpt.Overlap;
import vn.qlpt.Parallel;
import vn.qlpt.TestClock;
import vn.qlpt.TestData;
import vn.qlpt.TestData.Account;

@IntegrationTest
class InviteTest {

  private static final String EMAIL = "nguoithue01@example.com";
  private static final String NEW_PASSWORD = "mat-khau-moi";

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired TestData data;
  @Autowired TestClock clock;
  @Autowired Overlap overlap;

  private Account owner;
  private String ownerToken;

  @BeforeEach
  void logInAsOwner() throws Exception {
    owner = data.owner();
    ownerToken = data.login(owner).accessToken();
  }

  private ResultActions invite(UUID profile) throws Exception {
    return mvc.perform(post("/tenants/" + profile + "/invite", Map.of()).with(bearer(ownerToken)));
  }

  /** Sends an invitation and returns the token of its email. */
  private String invited(UUID profile, String email) throws Exception {
    invite(profile).andExpect(status().isNoContent());
    return data.emailedToken(email);
  }

  private ResultActions accept(String token) throws Exception {
    return mvc.perform(
        post("/auth/accept-invite", Map.of("token", token, "password", NEW_PASSWORD)));
  }

  private ResultActions acceptAs(String accessToken, String token) throws Exception {
    return mvc.perform(
        post("/auth/accept-invite", Map.of("token", token)).with(bearer(accessToken)));
  }

  private static void expectTokenInvalid(ResultActions result) throws Exception {
    result.andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("TOKEN_INVALID"));
  }

  private UUID accountOf(UUID profile) {
    return jdbc.queryForObject("SELECT user_id FROM tenants WHERE id = ?", UUID.class, profile);
  }

  private int tenantAccounts() {
    return jdbc.queryForObject("SELECT count(*) FROM users WHERE role = 'TENANT'", Integer.class);
  }

  @Test
  void FRAUTH03_inviteQueuesOneEmailWithoutTheToken() throws Exception {
    UUID profile = data.profile(owner, " NguoiThue01@Example.com ");

    String token = invited(profile, EMAIL);

    Map<String, Object> email = jdbc.queryForMap("SELECT * FROM notifications");
    assertThat(email).containsEntry("kind", "TENANT_INVITE").containsEntry("status", "PENDING");
    assertThat(jdbc.queryForObject("SELECT n::text FROM notifications n", String.class))
        .doesNotContain(token);
    assertThat(jdbc.queryForObject("SELECT t::text FROM one_time_tokens t", String.class))
        .doesNotContain(token);
  }

  @Test
  void FRAUTH03_failedInvitesCanBeListedPerOwner() throws Exception {
    invited(data.profile(owner, EMAIL), EMAIL);

    // FR-NOTI-01 shows failed emails to their owner; notifications itself has no owner_id
    assertThat(
            jdbc.queryForList(
                """
                SELECT t.owner_id FROM notifications n
                JOIN one_time_tokens k ON n.dedupe_key = 'token:' || k.id
                JOIN tenants t ON t.id = k.tenant_id
                """,
                UUID.class))
        .containsExactly(owner.id());
  }

  @Test
  void FRAUTH03_acceptingCreatesATenantAccountForTheProfile() throws Exception {
    UUID profile = data.profile(owner, EMAIL);

    accept(invited(profile, EMAIL))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.email").value(EMAIL))
        .andExpect(jsonPath("$.fullName").value("Người thuê 01"))
        .andExpect(jsonPath("$.role").value("TENANT"))
        .andExpect(jsonPath("$.id").value(accountOf(profile).toString()));

    data.login(EMAIL, NEW_PASSWORD);
  }

  @Test
  void AT03_inviteWorksOnce() throws Exception {
    String token = invited(data.profile(owner, EMAIL), EMAIL);
    accept(token).andExpect(status().isOk());

    expectTokenInvalid(accept(token));
  }

  @Test
  void AT03_inviteWorksUntilJustBefore72Hours() throws Exception {
    String token = invited(data.profile(owner, EMAIL), EMAIL);

    clock.advance(Duration.ofHours(72).minusSeconds(1));

    accept(token).andExpect(status().isOk());
  }

  @Test
  void AT03_inviteExpiresAfter72Hours() throws Exception {
    String token = invited(data.profile(owner, EMAIL), EMAIL);

    clock.advance(Duration.ofHours(72));

    expectTokenInvalid(accept(token));
    assertThat(tenantAccounts()).isZero();
  }

  @Test
  void AT03_parallelAcceptsCreateOneAccount() throws Exception {
    String token = invited(data.profile(owner, EMAIL), EMAIL);

    List<Integer> statuses =
        Parallel.run(6, () -> accept(token).andReturn().getResponse().getStatus());

    assertThat(statuses).containsExactlyInAnyOrder(200, 400, 400, 400, 400, 400);
    assertThat(tenantAccounts()).isEqualTo(1);
  }

  @Test
  void FRAUTH03_newInviteCancelsTheOldOne() throws Exception {
    UUID profile = data.profile(owner, EMAIL);
    String old = invited(profile, EMAIL);
    clock.advance(Duration.ofMinutes(1));
    String current = invited(profile, EMAIL);

    expectTokenInvalid(accept(old));
    accept(current).andExpect(status().isOk());
  }

  @Test
  void FRAUTH03_parallelInvitesLeaveOneWorkingLink() throws Exception {
    UUID profile = data.profile(owner, EMAIL);

    Parallel.run(6, () -> invite(profile).andExpect(status().isNoContent()));

    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM one_time_tokens WHERE used_at IS NULL AND expires_at > ?",
                Integer.class,
                Timestamp.from(clock.instant())))
        .isEqualTo(1);
  }

  @Test
  void FRAUTH03_newInviteWinsOverAnAcceptAtTheSameMoment() throws Exception {
    UUID profile = data.profile(owner, EMAIL);
    String token = invited(profile, EMAIL);

    int status =
        overlap.during(
            () -> jdbc.queryForList("SELECT id FROM tenants WHERE id = ? FOR UPDATE", profile),
            () ->
                jdbc.update(
                    "UPDATE one_time_tokens SET expires_at = ? WHERE tenant_id = ?",
                    Timestamp.from(clock.instant()),
                    profile),
            () -> accept(token).andReturn().getResponse().getStatus());

    assertThat(status).isEqualTo(400);
    assertThat(tenantAccounts()).isZero();
  }

  @Test
  void FRAUTH03_inviteDoesNotCancelInvitesOfOtherProfiles() throws Exception {
    String first = invited(data.profile(owner, EMAIL), EMAIL);
    invited(data.profile(owner, "nguoithue02@example.com"), "nguoithue02@example.com");

    accept(first).andExpect(status().isOk());
  }

  @Test
  void FRAUTH03_existingTenantLogsInToLinkAnotherProfile() throws Exception {
    Account tenant = data.tenant();
    data.link(data.profile(data.owner(), tenant.email()), tenant);
    UUID second = data.profile(owner, tenant.email());
    String token = invited(second, tenant.email());

    // Without logging in: no new account, and the invitation stays usable
    accept(token)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("EMAIL_TAKEN"))
        .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("Đăng nhập")));

    acceptAs(data.login(tenant).accessToken(), token)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(tenant.id().toString()));
    assertThat(accountOf(second)).isEqualTo(tenant.id());
    assertThat(tenantAccounts()).isEqualTo(1);
  }

  @Test
  void FRAUTH03_inviteCannotBeLinkedToAnotherEmail() throws Exception {
    UUID profile = data.profile(owner, EMAIL);
    String token = invited(profile, EMAIL);

    expectTokenInvalid(acceptAs(data.login(data.tenant()).accessToken(), token));

    assertThat(accountOf(profile)).isNull();
    accept(token).andExpect(status().isOk());
  }

  @Test
  void FRAUTH03_inviteStopsWorkingWhenTheProfileGetsAnotherEmail() throws Exception {
    UUID profile = data.profile(owner, "go-nham@example.com");
    String token = invited(profile, "go-nham@example.com");
    jdbc.update("UPDATE tenants SET email = ? WHERE id = ?", EMAIL, profile);

    // Otherwise the stranger at the mistyped address could set the password for the right one
    expectTokenInvalid(accept(token));
    assertThat(tenantAccounts()).isZero();
  }

  @Test
  void FRAUTH03_ownerEmailCannotBeInvited() throws Exception {
    invite(data.profile(owner, data.owner().email()))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("EMAIL_TAKEN"));

    assertThat(jdbc.queryForObject("SELECT count(*) FROM notifications", Integer.class)).isZero();
  }

  @Test
  void FRAUTH03_emailThatBecameAnOwnerAfterTheInviteIsRejected() throws Exception {
    String token = invited(data.profile(owner, EMAIL), EMAIL);
    mvc.perform(
            post(
                "/auth/register",
                Map.of("fullName", "Mai", "email", EMAIL, "password", "mat-khau-moi")))
        .andExpect(status().isCreated());

    accept(token)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("EMAIL_TAKEN"));
    acceptAs(data.login(EMAIL, "mat-khau-moi").accessToken(), token)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("EMAIL_TAKEN"));
  }

  @Test
  void FRAUTH03_oneAccountCannotHoldTwoProfilesOfTheSameOwner() throws Exception {
    Account tenant = data.tenant();
    data.link(data.profile(owner, tenant.email()), tenant);
    String token = invited(data.profile(owner, tenant.email()), tenant.email());

    acceptAs(data.login(tenant).accessToken(), token)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("EMAIL_TAKEN"));
  }

  @Test
  void FRAUTH03_profileWithoutEmailCannotBeInvited() throws Exception {
    invite(data.profile(owner, null))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
        .andExpect(jsonPath("$.detail").value("Hồ sơ này chưa có email"));
  }

  @Test
  void FRAUTH03_newAccountNeedsAPassword() throws Exception {
    String token = invited(data.profile(owner, EMAIL), EMAIL);

    mvc.perform(post("/auth/accept-invite", Map.of("token", token)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    mvc.perform(post("/auth/accept-invite", Map.of("token", token, "password", "a".repeat(9))))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[0].field").value("password"));

    accept(token).andExpect(status().isOk());
  }

  @Test
  void FRAUTH03_madeUpTokenIsRejected() throws Exception {
    expectTokenInvalid(accept("bia-dat"));
  }
}
