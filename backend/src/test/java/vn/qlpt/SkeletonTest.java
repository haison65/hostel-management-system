package vn.qlpt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

@IntegrationTest
class SkeletonTest {

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;

  @Test
  void migrationCreatesAllTablesOnAnEmptyDatabase() {
    assertThat(
            jdbc.queryForList(
                "SELECT version FROM flyway_schema_history WHERE success", String.class))
        .containsExactly("1");
    assertThat(
            jdbc.queryForList(
                """
                SELECT table_name FROM information_schema.tables
                WHERE table_schema = 'public' AND table_name <> 'flyway_schema_history'
                """,
                String.class))
        .containsExactlyInAnyOrder(
            "users",
            "refresh_tokens",
            "one_time_tokens",
            "properties",
            "rooms",
            "services",
            "service_prices",
            "bank_accounts",
            "tenants",
            "contracts",
            "contract_services",
            "meter_readings",
            "invoices",
            "invoice_lines",
            "bank_transactions",
            "payments",
            "ledger_entries",
            "notifications",
            "utility_bills",
            "audit_logs");
  }

  @Test
  void migrationInstallsTheAppendOnlyTriggers() {
    jdbc.update(
        """
        INSERT INTO audit_logs (actor_type, entity_type, entity_id, action)
        VALUES ('SYSTEM', 'test', gen_random_uuid(), 'TEST')
        """);
    assertThatThrownBy(() -> jdbc.update("UPDATE audit_logs SET action = 'CHANGED'"))
        .hasMessageContaining("APPEND_ONLY: audit_logs");
    assertThatThrownBy(() -> jdbc.update("DELETE FROM audit_logs"))
        .hasMessageContaining("APPEND_ONLY: audit_logs");
  }

  @Test
  void healthIsPublicAndReportsTheDatabase() throws Exception {
    mvc.perform(get("/actuator/health"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("UP"))
        .andExpect(jsonPath("$.components.db.status").value("UP"))
        .andExpect(jsonPath("$.components.db.details").doesNotExist());
  }

  @Test
  void openApiIsGenerated() throws Exception {
    mvc.perform(get("/v3/api-docs"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.openapi").exists())
        .andExpect(jsonPath("$.components.securitySchemes.bearer.scheme").value("bearer"))
        .andExpect(
            jsonPath("$.paths['/api/v1/tenants/{id}/invite'].post.parameters.length()").value(1));
  }
}
