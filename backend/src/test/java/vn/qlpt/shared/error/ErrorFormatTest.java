package vn.qlpt.shared.error;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.RequestDispatcher;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.qlpt.IntegrationTest;

/** SRS 7.1: every error is application/problem+json with code and traceId. */
@IntegrationTest
@Import(ErrorFormatTest.SampleController.class)
@ExtendWith(OutputCaptureExtension.class)
class ErrorFormatTest {

  @RestController
  static class SampleController {
    record Body(@NotBlank String name) {}

    @PostMapping("/test/body")
    void body(@Valid @RequestBody Body body) {}

    @GetMapping("/test/param")
    void param(@RequestParam @Max(100) int size) {}

    @GetMapping("/test/business")
    void business() {
      throw new AppException(ErrorCode.NOT_FOUND, "Không có phòng này");
    }

    @GetMapping("/test/crash")
    void crash() {
      throw new IllegalStateException("internal-detail");
    }
  }

  @Autowired MockMvc mvc;

  @Test
  void anonymousRequestGets401() throws Exception {
    expectProblem(mvc.perform(get("/api/v1/anything")), 401, "UNAUTHENTICATED")
        .andExpect(jsonPath("$.title").value("Bạn cần đăng nhập"));
  }

  @Test
  void unknownPathGets404() throws Exception {
    expectProblem(call(get("/api/v1/anything")), 404, "NOT_FOUND");
  }

  /** An endpoint without a rule in SecurityConfig belongs to owners. For others it is missing. */
  @Test
  void FRAUTH04_newEndpointIsClosedToTenants() throws Exception {
    mvc.perform(get("/test/param?size=1").with(user("test").roles("OWNER")))
        .andExpect(status().isOk());

    expectProblem(
        mvc.perform(get("/test/param?size=1").with(user("test").roles("TENANT"))),
        404,
        "NOT_FOUND");
  }

  @Test
  void invalidBodyListsTheFields() throws Exception {
    expectProblem(call(json("{\"name\":\"\"}")), 400, "VALIDATION_ERROR")
        .andExpect(jsonPath("$.errors.length()").value(1))
        .andExpect(jsonPath("$.errors[0].field").value("name"))
        .andExpect(jsonPath("$.errors[0].message").isNotEmpty());
  }

  @Test
  void invalidParameterListsTheParameter() throws Exception {
    expectProblem(call(get("/test/param?size=101")), 400, "VALIDATION_ERROR")
        .andExpect(jsonPath("$.errors[0].field").value("size"));
  }

  @Test
  void brokenJsonGets400() throws Exception {
    expectProblem(call(json("{")), 400, "VALIDATION_ERROR");
  }

  @Test
  void businessErrorKeepsItsCodeAndDetail() throws Exception {
    expectProblem(call(get("/test/business")), 404, "NOT_FOUND")
        .andExpect(jsonPath("$.detail").value("Không có phòng này"));
  }

  @Test
  void statusOutsideAppendixBUsesTheHttpStatusName() throws Exception {
    expectProblem(call(get("/test/body")), 405, "METHOD_NOT_ALLOWED");
  }

  @Test
  void crashHidesTheCauseAndLogsItWithTheSameTraceId(CapturedOutput output) throws Exception {
    String body =
        expectProblem(call(get("/test/crash")), 500, "INTERNAL_SERVER_ERROR")
            .andReturn()
            .getResponse()
            .getContentAsString();

    assertThat(body).doesNotContain("internal-detail");
    String traceId = body.replaceAll(".*\"traceId\":\"([0-9a-f]+)\".*", "$1");
    assertThat(output.getOut().lines())
        .anyMatch(line -> line.contains("internal-detail") && line.contains(traceId));
  }

  @Test
  void errorRaisedOutsideControllersHasTheSameFormat() throws Exception {
    expectProblem(
        call(get("/error").requestAttr(RequestDispatcher.ERROR_STATUS_CODE, 400)),
        400,
        "VALIDATION_ERROR");
  }

  private ResultActions call(MockHttpServletRequestBuilder request) throws Exception {
    return mvc.perform(request.with(user("test").roles("OWNER")));
  }

  private static MockHttpServletRequestBuilder json(String body) {
    return post("/test/body").contentType(MediaType.APPLICATION_JSON).content(body);
  }

  private static ResultActions expectProblem(ResultActions result, int status, String code)
      throws Exception {
    return result
        .andExpect(status().is(status))
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.status").value(status))
        .andExpect(jsonPath("$.code").value(code))
        .andExpect(jsonPath("$.traceId").value(matchesPattern("[0-9a-f]{32}")));
  }
}
