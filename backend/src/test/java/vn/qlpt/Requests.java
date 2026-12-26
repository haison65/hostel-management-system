package vn.qlpt;

import java.util.Map;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tools.jackson.databind.json.JsonMapper;

/** Short forms for calls to /api/v1. */
public final class Requests {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private Requests() {}

  public static MockHttpServletRequestBuilder get(String path, Object... ids) {
    return MockMvcRequestBuilders.get("/api/v1" + path, ids);
  }

  public static MockHttpServletRequestBuilder post(String path, Map<String, ?> body) {
    return send(HttpMethod.POST, "/api/v1" + path, body);
  }

  public static MockHttpServletRequestBuilder send(
      HttpMethod method, String path, Map<String, ?> body, Object... ids) {
    return MockMvcRequestBuilders.request(method, path, ids)
        .contentType(MediaType.APPLICATION_JSON)
        .content(JSON.writeValueAsString(body));
  }

  public static RequestPostProcessor bearer(String accessToken) {
    return request -> {
      request.addHeader("Authorization", "Bearer " + accessToken);
      return request;
    };
  }

  public static RequestPostProcessor from(String ip) {
    return request -> {
      request.setRemoteAddr(ip);
      return request;
    };
  }
}
