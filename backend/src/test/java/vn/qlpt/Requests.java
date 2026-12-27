package vn.qlpt;

import java.util.LinkedHashMap;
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

  /** Like Map.of, but keeps the order and allows null, which means "empty this field". */
  public static Map<String, Object> body(Object... namesAndValues) {
    Map<String, Object> body = new LinkedHashMap<>();
    for (int i = 0; i < namesAndValues.length; i += 2) {
      body.put((String) namesAndValues[i], namesAndValues[i + 1]);
    }
    return body;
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
