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

  /** 32 zero bytes */
  static final String ENCRYPTION_KEY = "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=";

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

  public UUID property(Account owner) {
    return jdbc.queryForObject(
        "INSERT INTO properties (owner_id, name, address) VALUES (?, 'Hoa Mai', '1 Đường Thử') RETURNING id",
        UUID.class,
        owner.id());
  }

  public UUID room(UUID property, String code) {
    return jdbc.queryForObject(
        "INSERT INTO rooms (property_id, code, base_rent) VALUES (?, ?, 2500000) RETURNING id",
        UUID.class,
        property,
        code);
  }

  /** Electricity, metered and still without a price. */
  public UUID electricity(UUID property) {
    return jdbc.queryForObject(
        """
        INSERT INTO services (property_id, name, kind, utility, unit)
        VALUES (?, 'Điện', 'METERED', 'ELECTRICITY', 'kWh') RETURNING id
        """,
        UUID.class,
        property);
  }

  public UUID price(UUID service, String effectiveFrom, String unitPrice) {
    return jdbc.queryForObject(
        """
        INSERT INTO service_prices (service_id, effective_from, model, unit_price)
        VALUES (?, ?::date, 'FLAT', ?::numeric) RETURNING id
        """,
        UUID.class,
        service,
        effectiveFrom,
        unitPrice);
  }

  public UUID bankAccount(Account owner) {
    return jdbc.queryForObject(
        """
        INSERT INTO bank_accounts
          (owner_id, bank_bin, bank_name, account_number, account_holder, webhook_secret_enc)
        VALUES (?, '970436', 'Vietcombank', ?, 'CHU TRO MAU', '\\x00') RETURNING id
        """,
        UUID.class,
        owner.id(),
        "%010d".formatted(sequence.incrementAndGet()));
  }

  /** P4 brings the endpoints that create contracts. */
  public UUID contract(Account owner, UUID room, String status) {
    return jdbc.queryForObject(
        """
        INSERT INTO contracts (owner_id, room_id, tenant_id, status, start_date, billing_from,
                               monthly_rent, occupant_count, cancel_reason)
        VALUES (?, ?, ?, ?, '2027-03-01', '2027-03-01', 2500000, 2, ?) RETURNING id
        """,
        UUID.class,
        owner.id(),
        room,
        profile(owner, null),
        status,
        status.equals("CANCELLED") ? "MUTUAL" : null);
  }

  /** P5 brings the endpoints that create invoices. This one has a line that used the price. */
  public void invoiceWithPrice(Account owner, UUID contract, UUID price, String status) {
    UUID invoice =
        jdbc.queryForObject(
            """
            INSERT INTO invoices (owner_id, contract_id, type, period, total_amount)
            VALUES (?, ?, 'MONTHLY', '2027-04', 211200) RETURNING id
            """,
            UUID.class,
            owner.id(),
            contract);
    jdbc.update(
        """
        INSERT INTO invoice_lines (invoice_id, kind, price_id, description, quantity, unit_price, amount)
        VALUES (?, 'METERED', ?, 'Điện', 88, 2400, 211200)
        """,
        invoice,
        price);
    if (!status.equals("DRAFT")) {
      jdbc.update(
          """
          UPDATE invoices SET status = ?, issue_date = '2027-04-01', due_date = '2027-04-06',
                 payment_code = ?, void_reason = ? WHERE id = ?
          """,
          status,
          "PT%08d".formatted(sequence.incrementAndGet()),
          status.equals("VOID") ? "Nhập nhầm" : null,
          invoice);
    }
  }

  /** The API as this person sees it. */
  public ApiClient client(Account account) throws Exception {
    return new ApiClient(mvc, login(account).accessToken());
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
