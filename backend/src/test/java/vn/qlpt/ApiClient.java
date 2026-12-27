package vn.qlpt;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static vn.qlpt.Requests.bearer;

import com.jayway.jsonpath.JsonPath;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Calls to /api/v1 by one logged-in person. */
public record ApiClient(MockMvc mvc, String accessToken) {

  public ResultActions get(String path) throws Exception {
    return send(HttpMethod.GET, path, Map.of());
  }

  public ResultActions post(String path, Map<String, ?> body) throws Exception {
    return send(HttpMethod.POST, path, body);
  }

  public ResultActions patch(String path, Map<String, ?> body) throws Exception {
    return send(HttpMethod.PATCH, path, body);
  }

  public ResultActions delete(String path) throws Exception {
    return send(HttpMethod.DELETE, path, Map.of());
  }

  /** Expects success and returns the id of the new thing. */
  public UUID create(String path, Map<String, ?> body) throws Exception {
    return UUID.fromString(read(post(path, body).andExpect(status().isCreated()), "$.id"));
  }

  private ResultActions send(HttpMethod method, String path, Map<String, ?> body) throws Exception {
    return mvc.perform(Requests.send(method, "/api/v1" + path, body).with(bearer(accessToken)));
  }

  public static <T> T read(ResultActions result, String jsonPath) throws Exception {
    return JsonPath.read(result.andReturn().getResponse().getContentAsString(), jsonPath);
  }

  /** The input was refused because of this field, and only this one (SRS 7.1). */
  public static ResultActions expectInvalid(ResultActions result, String field) throws Exception {
    return result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
        .andExpect(jsonPath("$.errors.length()").value(1))
        .andExpect(jsonPath("$.errors[0].field").value(field))
        .andExpect(jsonPath("$.errors[0].message").isNotEmpty());
  }

  public static ResultActions expectError(ResultActions result, int status, String code)
      throws Exception {
    return result.andExpect(status().is(status)).andExpect(jsonPath("$.code").value(code));
  }
}
