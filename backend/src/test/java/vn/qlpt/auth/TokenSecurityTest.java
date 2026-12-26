package vn.qlpt.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static vn.qlpt.Requests.bearer;
import static vn.qlpt.Requests.get;
import static vn.qlpt.Requests.post;
import static vn.qlpt.TestData.PASSWORD;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.web.servlet.MockMvc;
import vn.qlpt.IntegrationTest;
import vn.qlpt.TestClock;
import vn.qlpt.TestData;
import vn.qlpt.TestData.Account;
import vn.qlpt.TestData.Session;

@IntegrationTest
@ExtendWith(OutputCaptureExtension.class)
class TokenSecurityTest {

  @Autowired MockMvc mvc;
  @Autowired TestData data;

  private static String base64(String json) {
    return Base64.getUrlEncoder()
        .withoutPadding()
        .encodeToString(json.getBytes(StandardCharsets.UTF_8));
  }

  /** A token as this server would make it, up to the signature. */
  private static String unsigned(String algorithm, Account account) {
    long now = TestClock.START.getEpochSecond();
    return base64("{\"alg\":\"%s\"}".formatted(algorithm))
        + "."
        + base64(
            "{\"sub\":\"%s\",\"role\":\"OWNER\",\"iat\":%d,\"exp\":%d}"
                .formatted(account.id(), now, now + 900));
  }

  @Test
  void NFRSEC02_onlyTokensSignedWithTheServerKeyAreAccepted() throws Exception {
    Account owner = data.owner();
    String body = unsigned("HS256", owner);

    mvc.perform(get("/me").with(bearer(body + "." + TestData.hmac(body))))
        .andExpect(status().isOk());
    for (String forged :
        new String[] {
          body + "." + TestData.hmac(body + "x"),
          body + ".",
          unsigned("none", owner) + ".",
          "khong-phai-jwt"
        }) {
      mvc.perform(get("/me").with(bearer(forged)))
          .andExpect(status().isUnauthorized())
          .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
          .andExpect(jsonPath("$.traceId").isNotEmpty());
    }
  }

  @Test
  void NFRSEC05_corsIsOpenOnlyToTheFrontend() throws Exception {
    mvc.perform(
            options("/api/v1/auth/login")
                .header("Origin", "http://localhost:5173")
                .header("Access-Control-Request-Method", "POST")
                .header("Access-Control-Request-Headers", "content-type"))
        .andExpect(status().isOk())
        .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"))
        .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
    mvc.perform(
            options("/api/v1/auth/login")
                .header("Origin", "https://evil.example")
                .header("Access-Control-Request-Method", "POST"))
        .andExpect(status().isForbidden())
        .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
  }

  @Test
  void NFRPRI03_secretsDoNotReachTheLog(CapturedOutput output) throws Exception {
    Account owner = data.owner();
    Session session = data.login(owner);
    var refresh = post("/auth/refresh", Map.of()).cookie(session.refreshCookie());
    mvc.perform(refresh).andExpect(status().isOk());
    mvc.perform(refresh).andExpect(status().isUnauthorized());
    mvc.perform(get("/me").with(bearer(session.accessToken() + "x")))
        .andExpect(status().isUnauthorized());
    mvc.perform(post("/auth/forgot-password", Map.of("email", owner.email())))
        .andExpect(status().isNoContent());
    String resetToken = data.emailedToken(owner.email());
    var reset =
        post("/auth/reset-password", Map.of("token", resetToken, "password", "mat-khau-moi"));
    mvc.perform(reset).andExpect(status().isNoContent());
    mvc.perform(reset).andExpect(status().isBadRequest());

    assertThat(output.getAll())
        .doesNotContain(
            PASSWORD,
            "mat-khau-moi",
            session.accessToken(),
            session.refreshCookie().getValue(),
            resetToken);
  }
}
