package com.opsmanager.users;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.opsmanager.support.AbstractApiIntegrationTest;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

/** Testes de integração do perfil do usuário e troca de senha (USR-01 e AUTH-05). */
class UserProfileIntegrationTest extends AbstractApiIntegrationTest {

    @Test
    void perfilGetEPatchComAuditoriaEValidacoes() throws Exception {
        String email = uniqueEmail("perfil");
        JsonNode registered = register("Perfil " + uniqueSuffix(), "Nome Original", email);
        String accessToken = registered.get("accessToken").asText();
        String userId = registered.get("user").get("id").asText();

        mockMvc.perform(get("/api/v1/users/me").header("Authorization", bearer(accessToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(userId))
                .andExpect(jsonPath("$.name").value("Nome Original"))
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.createdAt").isNotEmpty());

        login(email, DEFAULT_PASSWORD);
        mockMvc.perform(get("/api/v1/users/me").header("Authorization", bearer(accessToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastLoginAt").isNotEmpty());

        mockMvc.perform(
                        patch("/api/v1/users/me")
                                .header("Authorization", bearer(accessToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("name", "  Nome Atualizado  "))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(userId))
                .andExpect(jsonPath("$.name").value("Nome Atualizado"));

        mockMvc.perform(
                        patch("/api/v1/users/me")
                                .header("Authorization", bearer(accessToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("name", "   "))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[0].field").value("name"));

        mockMvc.perform(
                        patch("/api/v1/users/me")
                                .header("Authorization", bearer(accessToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        mockMvc.perform(
                        patch("/api/v1/users/me")
                                .header("Authorization", bearer(accessToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("name", "x".repeat(121)))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[0].field").value("name"));

        MvcResult audit =
                mockMvc.perform(
                                get("/api/v1/audit-logs")
                                        .param("action", "USER_PROFILE_UPDATED")
                                        .header("Authorization", bearer(accessToken)))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.totalElements").value(1))
                        .andExpect(jsonPath("$.content[0].actorId").value(userId))
                        .andExpect(jsonPath("$.content[0].entityType").value("User"))
                        .andExpect(jsonPath("$.content[0].entityId").value(userId))
                        .andReturn();
        long auditId = body(audit).get("content").get(0).get("id").asLong();
        mockMvc.perform(
                        get("/api/v1/audit-logs/{id}", auditId)
                                .header("Authorization", bearer(accessToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.beforeState.name").value("Nome Original"))
                .andExpect(jsonPath("$.afterState.name").value("Nome Atualizado"));
    }

    @Test
    void trocaDeSenhaValidaRegrasERevogaSessoes() throws Exception {
        String email = uniqueEmail("senha");
        JsonNode registered = register("Senha " + uniqueSuffix(), "Troca Senha", email);
        String accessToken = registered.get("accessToken").asText();
        JsonNode logged = login(email, DEFAULT_PASSWORD);
        String refreshToken = logged.get("refreshToken").asText();
        String newPassword = "NovaSenha!2026";

        mockMvc.perform(
                        post("/api/v1/users/me/change-password")
                                .header("Authorization", bearer(accessToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        toJson(
                                                Map.of(
                                                        "currentPassword",
                                                        "Errada!2026",
                                                        "newPassword",
                                                        newPassword))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BUSINESS_RULE_VIOLATION"))
                .andExpect(jsonPath("$.detail").value("Senha atual incorreta."));

        mockMvc.perform(
                        post("/api/v1/users/me/change-password")
                                .header("Authorization", bearer(accessToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        toJson(
                                                Map.of(
                                                        "currentPassword",
                                                        DEFAULT_PASSWORD,
                                                        "newPassword",
                                                        "fraca"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[*].field", hasItem("newPassword")));

        mockMvc.perform(
                        post("/api/v1/users/me/change-password")
                                .header("Authorization", bearer(accessToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        toJson(
                                                Map.of(
                                                        "currentPassword", DEFAULT_PASSWORD,
                                                        "newPassword", DEFAULT_PASSWORD))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BUSINESS_RULE_VIOLATION"))
                .andExpect(
                        jsonPath("$.detail", containsString("deve ser diferente da senha atual")));

        mockMvc.perform(
                        post("/api/v1/users/me/change-password")
                                .header("Authorization", bearer(accessToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        toJson(
                                                Map.of(
                                                        "currentPassword", DEFAULT_PASSWORD,
                                                        "newPassword", newPassword))))
                .andExpect(status().isNoContent());

        // Sessões emitidas antes da troca são revogadas.
        assertThat(refreshRaw(refreshToken).getResponse().getStatus()).isEqualTo(401);

        MvcResult oldPasswordLogin = loginRaw(email, DEFAULT_PASSWORD, uniqueIp());
        assertThat(oldPasswordLogin.getResponse().getStatus()).isEqualTo(401);
        assertThat(body(oldPasswordLogin).get("code").asText()).isEqualTo("INVALID_CREDENTIALS");

        JsonNode newLogin = login(email, newPassword);
        assertThat(newLogin.get("activeOrganization").get("role").asText()).isEqualTo("ORG_ADMIN");

        MvcResult audit =
                mockMvc.perform(
                                get("/api/v1/audit-logs")
                                        .param("action", "PASSWORD_CHANGED")
                                        .header(
                                                "Authorization",
                                                bearer(newLogin.get("accessToken").asText())))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.totalElements").value(1))
                        .andExpect(jsonPath("$.content[0].entityType").value("User"))
                        .andReturn();
        long auditId = body(audit).get("content").get(0).get("id").asLong();
        MvcResult detail =
                mockMvc.perform(
                                get("/api/v1/audit-logs/{id}", auditId)
                                        .header(
                                                "Authorization",
                                                bearer(newLogin.get("accessToken").asText())))
                        .andExpect(status().isOk())
                        .andReturn();
        String detailJson = detail.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(detailJson)
                .doesNotContain(DEFAULT_PASSWORD)
                .doesNotContain(newPassword)
                .doesNotContain("password");
    }
}
