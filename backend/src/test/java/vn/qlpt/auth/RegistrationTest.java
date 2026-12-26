package vn.qlpt.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static vn.qlpt.Requests.post;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import vn.qlpt.IntegrationTest;
import vn.qlpt.Parallel;
import vn.qlpt.TestData;

@IntegrationTest
class RegistrationTest {

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired TestData data;

  private ResultActions register(String fullName, String email, String password) throws Exception {
    return mvc.perform(
        post("/auth/register", Map.of("fullName", fullName, "email", email, "password", password)));
  }

  @Test
  void FRAUTH01_createsAnOwnerWhoCanLogIn() throws Exception {
    register("Trần Thị Mai", " Mai@Example.com ", "mat-khau-moi")
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.id").isNotEmpty())
        .andExpect(jsonPath("$.email").value("mai@example.com"))
        .andExpect(jsonPath("$.fullName").value("Trần Thị Mai"))
        .andExpect(jsonPath("$.role").value("OWNER"))
        .andExpect(jsonPath("$.length()").value(4));

    data.login("mai@example.com", "mat-khau-moi");
  }

  @Test
  void NFRSEC01_passwordIsStoredAsBcryptWithCostFrom12() throws Exception {
    register("Mai", "mai@example.com", "mat-khau-moi").andExpect(status().isCreated());

    assertThat(jdbc.queryForObject("SELECT password_hash FROM users", String.class))
        .matches("\\$2[ab]\\$(1[2-9]|[23][0-9])\\$.{53}");
  }

  static Stream<Arguments> passwords() {
    return Stream.of(
        Arguments.of("9 characters", "a".repeat(9), 400),
        Arguments.of("10 characters", "a".repeat(10), 201),
        Arguments.of("BCrypt reads at most 72 bytes: 72", "a".repeat(72), 201),
        Arguments.of("73 bytes would be cut silently", "a".repeat(73), 400),
        Arguments.of("25 letters of 3 bytes are 75 bytes", "ệ".repeat(25), 400));
  }

  @ParameterizedTest(name = "{0} -> {2}")
  @MethodSource("passwords")
  void FRAUTH01_passwordLength(String name, String password, int status) throws Exception {
    ResultActions result = register("Mai", "mai@example.com", password);
    result.andExpect(status().is(status));
    if (status == 400) {
      result
          .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
          .andExpect(jsonPath("$.errors.length()").value(1))
          .andExpect(jsonPath("$.errors[0].field").value("password"));
    }
  }

  @Test
  void FRAUTH01_fieldErrorsAreInVietnamese() throws Exception {
    register(" ", "mai@example.com", "mat-khau-moi")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[0].field").value("fullName"))
        .andExpect(jsonPath("$.errors[0].message").value("Không được để trống"));
    register("Mai", "khong-phai-email", "mat-khau-moi")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[0].field").value("email"))
        .andExpect(jsonPath("$.errors[0].message").value("Email không đúng định dạng"));
  }

  @Test
  void FRAUTH01_emailIsUniqueIgnoringCase() throws Exception {
    register("Mai", "mai@example.com", "mat-khau-moi").andExpect(status().isCreated());

    register("Người khác", "MAI@example.COM", "mat-khau-khac")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("EMAIL_TAKEN"));
  }

  @Test
  void FRAUTH01_parallelRegistrationsCreateOneAccount() throws Exception {
    List<Integer> statuses =
        Parallel.run(
            6,
            () ->
                register("Mai", "mai@example.com", "mat-khau-moi")
                    .andReturn()
                    .getResponse()
                    .getStatus());

    assertThat(statuses).containsExactlyInAnyOrder(201, 409, 409, 409, 409, 409);
    assertThat(jdbc.queryForObject("SELECT count(*) FROM users", Integer.class)).isEqualTo(1);
  }
}
