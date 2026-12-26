package com.opsmanager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.opsmanager.support.AbstractIntegrationTest;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Testes de contexto e infraestrutura da Fase 0: Flyway, Actuator, segurança baseline, correlation
 * id e OpenAPI, tudo contra PostgreSQL e Redis reais.
 */
class OpsManagerApplicationTests extends AbstractIntegrationTest {

    private static final String UUID_PATTERN =
            "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}";

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbcTemplate;

    @Test
    void contextoCarregaComMigracoesFlywayAplicadas() {
        List<Map<String, Object>> history =
                jdbcTemplate.queryForList(
                        "SELECT version, description, success FROM flyway_schema_history"
                                + " ORDER BY installed_rank");

        assertThat(history).isNotEmpty();
        assertThat(history.get(0))
                .containsEntry("version", "1")
                .containsEntry("description", "baseline")
                .containsEntry("success", true);
    }

    @Test
    void healthRetornaUpComBancoERedis() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components.db.status").value("UP"))
                .andExpect(jsonPath("$.components.redis.status").value("UP"));
    }

    @Test
    void livenessEReadinessDisponiveis() throws Exception {
        mockMvc.perform(get("/actuator/health/liveness"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        mockMvc.perform(get("/actuator/health/readiness"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components.db.status").value("UP"))
                .andExpect(jsonPath("$.components.redis.status").value("UP"));
    }

    @Test
    void endpointProtegidoSemAutenticacaoRetorna401EmProblemDetail() throws Exception {
        mockMvc.perform(get("/api/v1/qualquer-recurso"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.title").value("Não autenticado"))
                .andExpect(
                        jsonPath("$.detail")
                                .value("Autenticação necessária para acessar este recurso."))
                .andExpect(jsonPath("$.instance").value("/api/v1/qualquer-recurso"))
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.traceId", matchesPattern(UUID_PATTERN)));
    }

    @Test
    void correlationIdValidoEcoaNaResposta() throws Exception {
        mockMvc.perform(get("/actuator/health").header("X-Request-Id", "test-correlation-123"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Request-Id", "test-correlation-123"));
    }

    @Test
    void correlationIdAusenteOuInvalidoGeraNovoUuid() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Request-Id", matchesPattern(UUID_PATTERN)));

        mockMvc.perform(get("/actuator/health").header("X-Request-Id", "curto"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Request-Id", matchesPattern(UUID_PATTERN)));
    }

    @Test
    void documentacaoOpenApiDisponivel() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openapi").isNotEmpty())
                .andExpect(jsonPath("$.info.title").value("OpsManager API"))
                .andExpect(jsonPath("$.info.license.name").value("MIT"))
                .andExpect(
                        jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"));
    }
}
