package vn.qlpt;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static vn.qlpt.Requests.post;

import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

/** Rows a test needs to exist beforehand. Each phase adds what it needs. */
public class TestData {

  static final String JWT_SECRET = "only-for-tests-only-for-tests-only-for-tests";

  public static final String PASSWORD = "mat-khau-cu";

  /** Low cost, so that logging in does not slow the tests down. */
  private static final String PASSWORD_HASH = new BCryptPasswordEncoder(4).encode(PASSWORD);

  public record Account(UUID id, String email) {}

  public record Session(String accessToken, Cookie refreshCookie) {}

  private final JdbcTemplate jdbc;
  private final MockMvc mvc;
  private final AtomicInteger sequence = new AtomicInteger();

  TestData(JdbcTemplate jdbc, MockMvc mvc) {
    this.jdbc = jdbc;
    this.mvc = mvc;
  }

  public Account owner() {
    return user("OWNER");
  }

  public Account tenant() {
    return user("TENANT");
  }

  private Account user(String role) {
    // Never the same address twice: failed logins are counted per address across tests
    String email = "%s%d@example.com".formatted(role.toLowerCase(), sequence.incrementAndGet());
    UUID id =
        jdbc.queryForObject(
            """
            INSERT INTO users (role, email, password_hash, full_name)
            VALUES (?, ?, ?, 'Người dùng thử') RETURNING id
            """,
            UUID.class,
            role,
            email,
            PASSWORD_HASH);
    return new Account(id, email);
  }

  /** A row in tenants: the owner's record about a person, with or without an account. */
  public UUID profile(Account owner, String email) {
    return jdbc.queryForObject(
        "INSERT INTO tenants (owner_id, full_name, email) VALUES (?, 'Người thuê 01', ?) RETURNING id",
        UUID.class,
        owner.id(),
        email);
  }

  public void link(UUID profile, Account tenant) {
    jdbc.update("UPDATE tenants SET user_id = ? WHERE id = ?", tenant.id(), profile);
  }

  public Session login(Account account) throws Exception {
    return login(account.email(), PASSWORD);
  }

  public Session login(String email, String password) throws Exception {
    return session(
        mvc.perform(post("/auth/login", Map.of("email", email, "password", password)))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse());
  }

  public static Session session(MockHttpServletResponse response) throws Exception {
    return new Session(
        JsonPath.read(response.getContentAsString(), "$.accessToken"),
        response.getCookie("refresh_token"));
  }

  /**
   * The token in the newest email to this address. The queue holds no token, only its id; the
   * sender of P8 rebuilds it in the same way.
   */
  public String emailedToken(String email) throws Exception {
    String key =
        jdbc.queryForObject(
            "SELECT dedupe_key FROM notifications WHERE recipient_email = ? ORDER BY created_at DESC LIMIT 1",
            String.class,
            email);
    return hmac("one-time-token:" + key.substring("token:".length()));
  }

  public static String hmac(String text) throws Exception {
    Mac mac = Mac.getInstance("HmacSHA256");
    mac.init(new SecretKeySpec(JWT_SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
    return Base64.getUrlEncoder()
        .withoutPadding()
        .encodeToString(mac.doFinal(text.getBytes(StandardCharsets.UTF_8)));
  }

  /** Changes when any row of any table changes. */
  public String fingerprint() {
    List<String> tables =
        jdbc.queryForList(
            "SELECT table_name FROM information_schema.tables WHERE table_schema = 'public' ORDER BY 1",
            String.class);
    StringBuilder all = new StringBuilder();
    for (String table : tables) {
      all.append(table)
          .append('=')
          .append(
              jdbc.queryForObject(
                  "SELECT md5(coalesce(string_agg(t::text, '|' ORDER BY t::text), '')) FROM %s t"
                      .formatted(table),
                  String.class))
          .append('\n');
    }
    return all.toString();
  }
}
