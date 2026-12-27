package com.opsmanager.audit.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Sanitização defensiva de estados de auditoria: nenhum segredo deve chegar ao log. */
class AuditSanitizerTest {

    @Test
    void estadoNuloOuVazioEhPreservado() {
        assertThat(AuditSanitizer.sanitize(null)).isNull();
        assertThat(AuditSanitizer.sanitize(Map.of())).isEmpty();
    }

    @Test
    void removeChavesBloqueadasEmQualquerNivelDoMapa() {
        Map<String, Object> state = new LinkedHashMap<>();
        state.put("name", "Ana");
        state.put("email", "ana@example.com");
        state.put("password", "segredo");
        state.put("userPassword", "segredo");
        state.put("PASSWORD_HASH", "hash");
        state.put("senha", "segredo");
        state.put("refreshToken", "token");
        state.put("tokenHash", "hash");
        state.put("secret", "segredo");
        state.put("segredo", "segredo");
        state.put("Authorization", "Bearer x");
        state.put("credential", "x");
        state.put("apiCredentials", "x");
        state.put("role", "ORG_ADMIN");

        Map<String, Object> sanitized = AuditSanitizer.sanitize(state);

        assertThat(sanitized)
                .containsExactly(
                        Map.entry("name", "Ana"),
                        Map.entry("email", "ana@example.com"),
                        Map.entry("role", "ORG_ADMIN"));
        // O mapa original não é mutado.
        assertThat(state).containsKey("password");
    }

    @Test
    void chaveNulaNaoEhTratadaComoBloqueada() {
        Map<String, Object> state = new HashMap<>();
        state.put(null, "valor");
        state.put("name", "Ana");

        Map<String, Object> sanitized = AuditSanitizer.sanitize(state);

        assertThat(sanitized).containsEntry(null, "valor").containsEntry("name", "Ana");
    }

    @Test
    void sanitizaMapasAninhadosEListasRecursivamente() {
        Map<String, Object> nested = new LinkedHashMap<>();
        nested.put("token", "abc");
        nested.put("role", "AGENT");
        Map<String, Object> deep = new LinkedHashMap<>();
        deep.put("clientSecret", "xyz");
        deep.put("departmentId", "dep-1");
        nested.put("details", deep);

        Map<String, Object> state = new LinkedHashMap<>();
        state.put("nested", nested);
        state.put("list", List.of("simples", 42, Map.of("password", "x", "name", "Bia")));
        state.put("maps", new ArrayList<>(List.of(nested)));
        state.put("nullValue", null);
        state.put("number", 10);

        Map<String, Object> sanitized = AuditSanitizer.sanitize(state);

        @SuppressWarnings("unchecked")
        Map<String, Object> sanitizedNested = (Map<String, Object>) sanitized.get("nested");
        assertThat(sanitizedNested).containsOnlyKeys("role", "details");
        assertThat(sanitizedNested.get("role")).isEqualTo("AGENT");
        @SuppressWarnings("unchecked")
        Map<String, Object> sanitizedDeep = (Map<String, Object>) sanitizedNested.get("details");
        assertThat(sanitizedDeep).containsExactly(Map.entry("departmentId", "dep-1"));

        @SuppressWarnings("unchecked")
        List<Object> sanitizedList = (List<Object>) sanitized.get("list");
        assertThat(sanitizedList.get(0)).isEqualTo("simples");
        assertThat(sanitizedList.get(1)).isEqualTo(42);
        assertThat(sanitizedList.get(2)).isEqualTo(Map.of("name", "Bia"));

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> sanitizedMaps = (List<Map<String, Object>>) sanitized.get("maps");
        assertThat(sanitizedMaps).hasSize(1);
        assertThat(sanitizedMaps.get(0)).containsOnlyKeys("role", "details");

        assertThat(sanitized).containsKey("nullValue");
        assertThat(sanitized.get("nullValue")).isNull();
        assertThat(sanitized.get("number")).isEqualTo(10);
    }
}
