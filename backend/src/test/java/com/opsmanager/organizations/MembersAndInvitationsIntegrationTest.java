package com.opsmanager.organizations;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.opsmanager.support.AbstractApiIntegrationTest;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Testes de integração de gestão de membros e convites (ORG-03, ORG-04), incluindo os efeitos de
 * desativação/mudança de papel sobre as sessões emitidas.
 */
class MembersAndInvitationsIntegrationTest extends AbstractApiIntegrationTest {

    @Autowired private JdbcTemplate jdbcTemplate;

    @Test
    void membrosListagemFiltrosPaginacaoEAtualizacoesComAuditoria() throws Exception {
        String suffix = uniqueSuffix();
        String adminEmail = uniqueEmail("mem-admin");
        JsonNode admin = register("Membros " + suffix, "Admin Membros", adminEmail);
        String adminToken = admin.get("accessToken").asText();
        String adminId = admin.get("user").get("id").asText();
        String deptA = createDepartment(adminToken, "Operações " + suffix);
        String deptB = createDepartment(adminToken, "Financeiro " + suffix);

        String brunoEmail = uniqueEmail("bruno");
        inviteAndLogin(adminToken, brunoEmail, "AGENT", deptA, "Bruno Lima");
        String carlaEmail = uniqueEmail("carla");
        inviteAndLogin(adminToken, carlaEmail, "REQUESTER", null, "Carla Dias");
        String auditorEmail = uniqueEmail("auditora");
        JsonNode auditor =
                inviteAndLogin(adminToken, auditorEmail, "AUDITOR", null, "Alice Auditora");
        String brunoMembershipId = memberIdByEmail(adminToken, brunoEmail);
        String adminMembershipId = memberIdByEmail(adminToken, adminEmail);

        mockMvc.perform(get("/api/v1/members").header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.content", hasSize(4)))
                .andExpect(jsonPath("$.content[0].name").value("Admin Membros"))
                .andExpect(jsonPath("$.content[1].name").value("Alice Auditora"))
                .andExpect(jsonPath("$.content[2].name").value("Bruno Lima"))
                .andExpect(jsonPath("$.content[3].name").value("Carla Dias"))
                .andExpect(jsonPath("$.content[2].role").value("AGENT"))
                .andExpect(jsonPath("$.content[2].status").value("ACTIVE"))
                .andExpect(jsonPath("$.content[2].departmentId").value(deptA))
                .andExpect(jsonPath("$.content[2].departmentName").value("Operações " + suffix))
                .andExpect(jsonPath("$.content[2].userId").value(not(adminId)));

        mockMvc.perform(
                        get("/api/v1/members")
                                .param("role", "AGENT")
                                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].email").value(brunoEmail));

        mockMvc.perform(
                        get("/api/v1/members")
                                .param("status", "ACTIVE")
                                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(4));

        mockMvc.perform(
                        get("/api/v1/members")
                                .param("departmentId", deptA)
                                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].email").value(brunoEmail));

        mockMvc.perform(
                        get("/api/v1/members")
                                .param("q", "CARLA")
                                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].email").value(carlaEmail));

        mockMvc.perform(
                        get("/api/v1/members")
                                .param("page", "1")
                                .param("size", "2")
                                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.content[0].name").value("Bruno Lima"))
                .andExpect(jsonPath("$.content[1].name").value("Carla Dias"));

        mockMvc.perform(
                        get("/api/v1/members")
                                .param("role", "INVALIDO")
                                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BUSINESS_RULE_VIOLATION"));

        mockMvc.perform(
                        get("/api/v1/members")
                                .param("status", "INVALIDO")
                                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BUSINESS_RULE_VIOLATION"));

        mockMvc.perform(
                        get("/api/v1/members")
                                .param("size", "0")
                                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BUSINESS_RULE_VIOLATION"));

        mockMvc.perform(
                        get("/api/v1/members")
                                .param("page", "-1")
                                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(
                        get("/api/v1/members")
                                .param("departmentId", "nao-e-uuid")
                                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[0].field").value("departmentId"));

        mockMvc.perform(
                        get("/api/v1/members")
                                .header(
                                        "Authorization",
                                        bearer(auditor.get("accessToken").asText())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(4));

        // Somente ORG_ADMIN altera membros.
        mockMvc.perform(
                        patch("/api/v1/members/{id}", brunoMembershipId)
                                .header(
                                        "Authorization",
                                        bearer(auditor.get("accessToken").asText()))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("role", "MANAGER"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        // Papel AGENT -> MANAGER.
        mockMvc.perform(
                        patch("/api/v1/members/{id}", brunoMembershipId)
                                .header("Authorization", bearer(adminToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("role", "MANAGER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("MANAGER"))
                .andExpect(jsonPath("$.departmentId").value(deptA));

        // Departamento deptA -> deptB.
        mockMvc.perform(
                        patch("/api/v1/members/{id}", brunoMembershipId)
                                .header("Authorization", bearer(adminToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("departmentId", deptB))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("MANAGER"))
                .andExpect(jsonPath("$.departmentId").value(deptB))
                .andExpect(jsonPath("$.departmentName").value("Financeiro " + suffix));

        // PATCH sem alterações efetivas devolve o membro sem publicar auditoria.
        mockMvc.perform(
                        patch("/api/v1/members/{id}", brunoMembershipId)
                                .header("Authorization", bearer(adminToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("role", "MANAGER", "departmentId", deptB))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("MANAGER"));

        // Departamento inexistente ou inativo -> 422.
        mockMvc.perform(
                        patch("/api/v1/members/{id}", brunoMembershipId)
                                .header("Authorization", bearer(adminToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("departmentId", UUID.randomUUID()))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("UNPROCESSABLE_ENTITY"));

        String inactiveDept = createDepartment(adminToken, "Inativo " + suffix);
        mockMvc.perform(
                        delete("/api/v1/departments/{id}", inactiveDept)
                                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isNoContent());
        mockMvc.perform(
                        patch("/api/v1/members/{id}", brunoMembershipId)
                                .header("Authorization", bearer(adminToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("departmentId", inactiveDept))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("UNPROCESSABLE_ENTITY"));

        mockMvc.perform(
                        patch("/api/v1/members/{id}", UUID.randomUUID())
                                .header("Authorization", bearer(adminToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("status", "DISABLED"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

        mockMvc.perform(
                        patch("/api/v1/members/{id}", brunoMembershipId)
                                .header("Authorization", bearer(adminToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("role", "SUPER"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[0].field").value("role"));

        // Desativar e reativar.
        mockMvc.perform(
                        patch("/api/v1/members/{id}", brunoMembershipId)
                                .header("Authorization", bearer(adminToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("status", "DISABLED"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DISABLED"));
        mockMvc.perform(
                        patch("/api/v1/members/{id}", brunoMembershipId)
                                .header("Authorization", bearer(adminToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("status", "ACTIVE"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        // Auditoria de cada alteração com antes/depois.
        MvcResult roleAudit =
                mockMvc.perform(
                                get("/api/v1/audit-logs")
                                        .param("action", "MEMBER_ROLE_CHANGED")
                                        .header("Authorization", bearer(adminToken)))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.totalElements").value(1))
                        .andExpect(jsonPath("$.content[0].entityType").value("Membership"))
                        .andExpect(jsonPath("$.content[0].entityId").value(brunoMembershipId))
                        .andReturn();
        long roleAuditId = body(roleAudit).get("content").get(0).get("id").asLong();
        mockMvc.perform(
                        get("/api/v1/audit-logs/{id}", roleAuditId)
                                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.beforeState.role").value("AGENT"))
                .andExpect(jsonPath("$.afterState.role").value("MANAGER"));

        MvcResult departmentAudit =
                mockMvc.perform(
                                get("/api/v1/audit-logs")
                                        .param("action", "MEMBER_DEPARTMENT_CHANGED")
                                        .header("Authorization", bearer(adminToken)))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.totalElements").value(1))
                        .andReturn();
        long departmentAuditId = body(departmentAudit).get("content").get(0).get("id").asLong();
        mockMvc.perform(
                        get("/api/v1/audit-logs/{id}", departmentAuditId)
                                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.beforeState.departmentId").value(deptA))
                .andExpect(jsonPath("$.afterState.departmentId").value(deptB));

        MvcResult disabledAudit =
                mockMvc.perform(
                                get("/api/v1/audit-logs")
                                        .param("action", "MEMBER_DISABLED")
                                        .header("Authorization", bearer(adminToken)))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.totalElements").value(1))
                        .andReturn();
        mockMvc.perform(
                        get(
                                        "/api/v1/audit-logs/{id}",
                                        body(disabledAudit)
                                                .get("content")
                                                .get(0)
                                                .get("id")
                                                .asLong())
                                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.beforeState.status").value("ACTIVE"))
                .andExpect(jsonPath("$.afterState.status").value("DISABLED"));

        mockMvc.perform(
                        get("/api/v1/audit-logs")
                                .param("action", "MEMBER_REACTIVATED")
                                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));

        // Ninguém altera o próprio papel nem o próprio status.
        mockMvc.perform(
                        patch("/api/v1/members/{id}", adminMembershipId)
                                .header("Authorization", bearer(adminToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("role", "MANAGER"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BUSINESS_RULE_VIOLATION"))
                .andExpect(jsonPath("$.detail", containsString("próprio papel")));
        mockMvc.perform(
                        patch("/api/v1/members/{id}", adminMembershipId)
                                .header("Authorization", bearer(adminToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("status", "DISABLED"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("próprio papel")));
    }

    @Test
    void desativacaoEMudancaDePapelInvalidamSessoesEmitidas() throws Exception {
        String agentEmail = uniqueEmail("sessao");
        JsonNode admin =
                register("Sessões " + uniqueSuffix(), "Admin Sessões", uniqueEmail("ses-admin"));
        String adminToken = admin.get("accessToken").asText();
        JsonNode agent = inviteAndLogin(adminToken, agentEmail, "AGENT", null, "Agente Sessão");
        String membershipId = memberIdByEmail(adminToken, agentEmail);

        String firstAccess = agent.get("accessToken").asText();
        String firstRefresh = agent.get("refreshToken").asText();

        mockMvc.perform(
                        patch("/api/v1/members/{id}", membershipId)
                                .header("Authorization", bearer(adminToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("role", "AUDITOR"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("AUDITOR"));

        mockMvc.perform(get("/api/v1/auth/me").header("Authorization", bearer(firstAccess)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        assertThat(refreshRaw(firstRefresh).getResponse().getStatus()).isEqualTo(401);

        JsonNode relogged = login(agentEmail, DEFAULT_PASSWORD);
        String auditorAccess = relogged.get("accessToken").asText();
        String auditorRefresh = relogged.get("refreshToken").asText();
        mockMvc.perform(get("/api/v1/members").header("Authorization", bearer(auditorAccess)))
                .andExpect(status().isOk());

        mockMvc.perform(
                        patch("/api/v1/members/{id}", membershipId)
                                .header("Authorization", bearer(adminToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("status", "DISABLED"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DISABLED"));

        mockMvc.perform(get("/api/v1/auth/me").header("Authorization", bearer(auditorAccess)))
                .andExpect(status().isUnauthorized());
        assertThat(refreshRaw(auditorRefresh).getResponse().getStatus()).isEqualTo(401);
        MvcResult blockedLogin = loginRaw(agentEmail, DEFAULT_PASSWORD, uniqueIp());
        assertThat(blockedLogin.getResponse().getStatus()).isEqualTo(401);
        assertThat(body(blockedLogin).get("code").asText()).isEqualTo("INVALID_CREDENTIALS");

        mockMvc.perform(
                        patch("/api/v1/members/{id}", membershipId)
                                .header("Authorization", bearer(adminToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("status", "ACTIVE"))))
                .andExpect(status().isOk());
        assertThat(
                        login(agentEmail, DEFAULT_PASSWORD)
                                .get("activeOrganization")
                                .get("role")
                                .asText())
                .isEqualTo("AUDITOR");
    }

    @Test
    void convitesFluxoCompletoValidacoesEStatusDerivados() throws Exception {
        String suffix = uniqueSuffix();
        String adminEmail = uniqueEmail("conv-admin");
        JsonNode admin = register("Convites " + suffix, "Admin Convites", adminEmail);
        String adminToken = admin.get("accessToken").asText();
        String orgId = admin.get("activeOrganization").get("id").asText();
        String deptId = createDepartment(adminToken, "Convites Dept " + suffix);

        String inviteEmail = uniqueEmail("convidado");
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("email", inviteEmail.toUpperCase());
        payload.put("role", "AGENT");
        payload.put("departmentId", deptId);
        MvcResult createdResult =
                mockMvc.perform(
                                post("/api/v1/invitations")
                                        .header("Authorization", bearer(adminToken))
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(toJson(payload)))
                        .andExpect(status().isCreated())
                        .andExpect(header().exists("Location"))
                        .andExpect(jsonPath("$.email").value(inviteEmail))
                        .andExpect(jsonPath("$.role").value("AGENT"))
                        .andExpect(jsonPath("$.departmentId").value(deptId))
                        .andExpect(jsonPath("$.departmentName").value("Convites Dept " + suffix))
                        .andExpect(jsonPath("$.status").value("PENDING"))
                        .andExpect(jsonPath("$.token").isNotEmpty())
                        .andReturn();
        JsonNode created = body(createdResult);
        String invitationId = created.get("id").asText();
        String token = created.get("token").asText();
        assertThat(createdResult.getResponse().getHeader("Location"))
                .isEqualTo("/api/v1/invitations/" + invitationId);
        assertThat(
                        Duration.between(
                                Instant.parse(created.get("createdAt").asText()),
                                Instant.parse(created.get("expiresAt").asText())))
                .isEqualTo(Duration.ofHours(72));

        // Listagem nunca expõe o token nem o hash.
        MvcResult listResult =
                mockMvc.perform(
                                get("/api/v1/invitations")
                                        .header("Authorization", bearer(adminToken)))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$", hasSize(1)))
                        .andExpect(jsonPath("$[0].id").value(invitationId))
                        .andExpect(jsonPath("$[0].status").value("PENDING"))
                        .andExpect(jsonPath("$[0].email").value(inviteEmail))
                        .andExpect(jsonPath("$[0].departmentName").value("Convites Dept " + suffix))
                        .andReturn();
        String listJson = listResult.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(listJson).doesNotContain(token).doesNotContain("token");
        String tokenHash = com.opsmanager.shared.application.security.SecureTokens.sha256Hex(token);
        assertThat(listJson).doesNotContain(tokenHash);

        mockMvc.perform(
                        get("/api/v1/invitations")
                                .param("status", "PENDING")
                                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
        mockMvc.perform(
                        get("/api/v1/invitations")
                                .param("status", "ACCEPTED")
                                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
        mockMvc.perform(
                        get("/api/v1/invitations")
                                .param("status", "INVALIDO")
                                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BUSINESS_RULE_VIOLATION"));

        // Criação: duplicado pendente, papel proibido, e-mail já membro e departamento inválido.
        mockMvc.perform(
                        post("/api/v1/invitations")
                                .header("Authorization", bearer(adminToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("email", inviteEmail, "role", "AGENT"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"))
                .andExpect(jsonPath("$.detail", containsString("convite pendente")));

        mockMvc.perform(
                        post("/api/v1/invitations")
                                .header("Authorization", bearer(adminToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        toJson(
                                                Map.of(
                                                        "email",
                                                        uniqueEmail("adm"),
                                                        "role",
                                                        "ORG_ADMIN"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[0].field").value("role"));

        mockMvc.perform(
                        post("/api/v1/invitations")
                                .header("Authorization", bearer(adminToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("email", adminEmail, "role", "AGENT"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail", containsString("já pertence à organização")));

        mockMvc.perform(
                        post("/api/v1/invitations")
                                .header("Authorization", bearer(adminToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        toJson(
                                                Map.of(
                                                        "email", uniqueEmail("semdept"),
                                                        "role", "AGENT",
                                                        "departmentId",
                                                                UUID.randomUUID().toString()))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("UNPROCESSABLE_ENTITY"));

        String inactiveDept = createDepartment(adminToken, "Dept Inativo Conv " + suffix);
        mockMvc.perform(
                        delete("/api/v1/departments/{id}", inactiveDept)
                                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isNoContent());
        mockMvc.perform(
                        post("/api/v1/invitations")
                                .header("Authorization", bearer(adminToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        toJson(
                                                Map.of(
                                                        "email",
                                                        uniqueEmail("inativo"),
                                                        "role",
                                                        "AGENT",
                                                        "departmentId",
                                                        inactiveDept))))
                .andExpect(status().isUnprocessableEntity());

        // Aceite: erros de validação e token desconhecido.
        MvcResult weakPassword = acceptInvitationRaw(token, "Novo Convidado", "fraca");
        assertThat(weakPassword.getResponse().getStatus()).isEqualTo(400);
        assertThat(body(weakPassword).get("code").asText()).isEqualTo("BUSINESS_RULE_VIOLATION");
        assertThat(body(weakPassword).get("detail").asText()).contains("A senha deve ter entre");

        MvcResult missingName = acceptInvitationRaw(token, null, DEFAULT_PASSWORD);
        assertThat(missingName.getResponse().getStatus()).isEqualTo(400);
        assertThat(body(missingName).get("detail").asText()).contains("Nome é obrigatório");

        assertThat(
                        acceptInvitationRaw("token-desconhecido", "Alguém", DEFAULT_PASSWORD)
                                .getResponse()
                                .getStatus())
                .isEqualTo(404);

        // Aceite válido cria usuário e membership.
        MvcResult accepted = acceptInvitationRaw(token, "Novo Convidado", DEFAULT_PASSWORD);
        assertThat(accepted.getResponse().getStatus()).isEqualTo(200);
        JsonNode acceptedBody = body(accepted);
        assertThat(acceptedBody.get("organizationId").asText()).isEqualTo(orgId);
        assertThat(acceptedBody.get("organizationName").asText()).isEqualTo("Convites " + suffix);
        assertThat(acceptedBody.get("email").asText()).isEqualTo(inviteEmail);
        assertThat(acceptedBody.get("role").asText()).isEqualTo("AGENT");
        assertThat(acceptedBody.get("token")).isNull();

        JsonNode logged = login(inviteEmail, DEFAULT_PASSWORD);
        assertThat(logged.get("user").get("name").asText()).isEqualTo("Novo Convidado");
        assertThat(logged.get("activeOrganization").get("role").asText()).isEqualTo("AGENT");

        MvcResult acceptedAgain = acceptInvitationRaw(token, "Novo Convidado", DEFAULT_PASSWORD);
        assertThat(acceptedAgain.getResponse().getStatus()).isEqualTo(400);
        assertThat(body(acceptedAgain).get("detail").asText()).contains("já foi aceito");

        mockMvc.perform(
                        get("/api/v1/invitations")
                                .param("status", "ACCEPTED")
                                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].acceptedAt").isNotEmpty());

        mockMvc.perform(
                        delete("/api/v1/invitations/{id}", invitationId)
                                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("já foi aceito")));

        // Auditoria do convite sem tokens/segredos.
        MvcResult createdAudit =
                mockMvc.perform(
                                get("/api/v1/audit-logs")
                                        .param("action", "INVITATION_CREATED")
                                        .header("Authorization", bearer(adminToken)))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.totalElements").value(1))
                        .andExpect(jsonPath("$.content[0].entityType").value("Invitation"))
                        .andExpect(jsonPath("$.content[0].entityId").value(invitationId))
                        .andReturn();
        MvcResult createdAuditDetail =
                mockMvc.perform(
                                get(
                                                "/api/v1/audit-logs/{id}",
                                                body(createdAudit)
                                                        .get("content")
                                                        .get(0)
                                                        .get("id")
                                                        .asLong())
                                        .header("Authorization", bearer(adminToken)))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.afterState.email").value(inviteEmail))
                        .andExpect(jsonPath("$.afterState.role").value("AGENT"))
                        .andExpect(jsonPath("$.afterState.departmentId").value(deptId))
                        .andReturn();
        String createdAuditJson =
                createdAuditDetail.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(createdAuditJson).doesNotContain(token).doesNotContain(tokenHash);

        MvcResult acceptedAudit =
                mockMvc.perform(
                                get("/api/v1/audit-logs")
                                        .param("action", "INVITATION_ACCEPTED")
                                        .header("Authorization", bearer(adminToken)))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.totalElements").value(1))
                        .andExpect(jsonPath("$.content[0].actorEmail").value(inviteEmail))
                        .andExpect(jsonPath("$.content[0].entityType").value("Membership"))
                        .andReturn();
        mockMvc.perform(
                        get(
                                        "/api/v1/audit-logs/{id}",
                                        body(acceptedAudit)
                                                .get("content")
                                                .get(0)
                                                .get("id")
                                                .asLong())
                                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.afterState.email").value(inviteEmail))
                .andExpect(jsonPath("$.afterState.role").value("AGENT"))
                .andExpect(jsonPath("$.afterState.departmentId").value(deptId));

        // Convite revogado e idempotência da revogação.
        String revokeEmail = uniqueEmail("revogado");
        JsonNode second = createInvitation(adminToken, revokeEmail, "REQUESTER", null);
        mockMvc.perform(
                        delete("/api/v1/invitations/{id}", second.get("id").asText())
                                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isNoContent());
        mockMvc.perform(
                        delete("/api/v1/invitations/{id}", second.get("id").asText())
                                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isNoContent());
        mockMvc.perform(
                        get("/api/v1/invitations")
                                .param("status", "REVOKED")
                                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(second.get("id").asText()))
                .andExpect(jsonPath("$[0].revokedAt").isNotEmpty());
        MvcResult revokedAccept =
                acceptInvitationRaw(second.get("token").asText(), "Revogado", DEFAULT_PASSWORD);
        assertThat(revokedAccept.getResponse().getStatus()).isEqualTo(400);
        assertThat(body(revokedAccept).get("detail").asText()).contains("revogado");
        mockMvc.perform(
                        get("/api/v1/audit-logs")
                                .param("action", "INVITATION_REVOKED")
                                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));

        // Convite expirado (força expiração no banco): status derivado e aceite recusado.
        String expiredEmail = uniqueEmail("expirado");
        JsonNode third = createInvitation(adminToken, expiredEmail, "AUDITOR", null);
        jdbcTemplate.update(
                "update invitations set expires_at = now() - interval '1 hour' where id = ?",
                UUID.fromString(third.get("id").asText()));
        mockMvc.perform(
                        get("/api/v1/invitations")
                                .param("status", "EXPIRED")
                                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(third.get("id").asText()));
        MvcResult expiredAccept =
                acceptInvitationRaw(third.get("token").asText(), "Expirado", DEFAULT_PASSWORD);
        assertThat(expiredAccept.getResponse().getStatus()).isEqualTo(400);
        assertThat(body(expiredAccept).get("detail").asText()).contains("expirado");
        mockMvc.perform(
                        delete("/api/v1/invitations/{id}", third.get("id").asText())
                                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("expirado")));

        // Convite para e-mail que já tem usuário em outra organização: aceite reaproveita o
        // usuário.
        String otherEmail = uniqueEmail("outra-org");
        register("Outra Organização " + suffix, "Outra Admin", otherEmail);
        JsonNode fourth = createInvitation(adminToken, otherEmail, "AUDITOR", null);
        assertThat(
                        acceptInvitationRaw(fourth.get("token").asText(), null, null)
                                .getResponse()
                                .getStatus())
                .isEqualTo(200);
        JsonNode otherLogin = login(otherEmail, DEFAULT_PASSWORD);
        assertThat(otherLogin.get("organizations")).hasSize(2);
        mockMvc.perform(
                        get("/api/v1/members")
                                .param("q", otherEmail)
                                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].role").value("AUDITOR"));
    }

    @Test
    void autoalteracaoEPromocaoDeAdminSaoControladas() throws Exception {
        String suffix = uniqueSuffix();
        String adminEmail = uniqueEmail("adm-pro");
        JsonNode admin = register("Admins " + suffix, "Admin Original", adminEmail);
        String adminToken = admin.get("accessToken").asText();
        String managerEmail = uniqueEmail("mgr-pro");
        inviteAndLogin(adminToken, managerEmail, "MANAGER", null, "Gerente Promovido");
        String adminMembershipId = memberIdByEmail(adminToken, adminEmail);
        String managerMembershipId = memberIdByEmail(adminToken, managerEmail);
        String deptId = createDepartment(adminToken, "Dept Admin " + suffix);

        // Autoalteração de papel/status é bloqueada, mas departamento próprio é permitido.
        mockMvc.perform(
                        patch("/api/v1/members/{id}", adminMembershipId)
                                .header("Authorization", bearer(adminToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("role", "MANAGER"))))
                .andExpect(status().isBadRequest());
        mockMvc.perform(
                        patch("/api/v1/members/{id}", adminMembershipId)
                                .header("Authorization", bearer(adminToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("status", "DISABLED"))))
                .andExpect(status().isBadRequest());
        mockMvc.perform(
                        patch("/api/v1/members/{id}", adminMembershipId)
                                .header("Authorization", bearer(adminToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("departmentId", deptId))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.departmentId").value(deptId));

        // ORG_ADMIN só é atribuído por ORG_ADMIN (promoção via PATCH /members).
        mockMvc.perform(
                        patch("/api/v1/members/{id}", managerMembershipId)
                                .header("Authorization", bearer(adminToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("role", "ORG_ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ORG_ADMIN"));

        JsonNode promoted = login(managerEmail, DEFAULT_PASSWORD);
        String promotedToken = promoted.get("accessToken").asText();

        // Novo admin rebaixa o admin original; sessões antigas do rebaixado são revogadas.
        mockMvc.perform(
                        patch("/api/v1/members/{id}", adminMembershipId)
                                .header("Authorization", bearer(promotedToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("role", "MANAGER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("MANAGER"));

        mockMvc.perform(get("/api/v1/members").header("Authorization", bearer(adminToken)))
                .andExpect(status().isUnauthorized());

        JsonNode demoted = login(adminEmail, DEFAULT_PASSWORD);
        assertThat(demoted.get("activeOrganization").get("role").asText()).isEqualTo("MANAGER");
        // MANAGER ainda lista membros, mas perdeu a permissão de alterá-los.
        mockMvc.perform(
                        get("/api/v1/members")
                                .header(
                                        "Authorization",
                                        bearer(demoted.get("accessToken").asText())))
                .andExpect(status().isOk());
        mockMvc.perform(
                        patch("/api/v1/members/{id}", managerMembershipId)
                                .header(
                                        "Authorization",
                                        bearer(demoted.get("accessToken").asText()))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("role", "AGENT"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        // Único ORG_ADMIN ativo não pode ser rebaixado/desativado (autoalteração bloqueada).
        mockMvc.perform(
                        patch("/api/v1/members/{id}", managerMembershipId)
                                .header("Authorization", bearer(promotedToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("role", "MANAGER"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BUSINESS_RULE_VIOLATION"));
        mockMvc.perform(
                        get("/api/v1/members")
                                .param("role", "ORG_ADMIN")
                                .header("Authorization", bearer(promotedToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].email").value(managerEmail));
    }

    private String memberIdByEmail(String adminToken, String email) throws Exception {
        MvcResult result =
                mockMvc.perform(
                                get("/api/v1/members")
                                        .param("q", email)
                                        .header("Authorization", bearer(adminToken)))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.totalElements").value(1))
                        .andReturn();
        return body(result).get("content").get(0).get("id").asText();
    }
}
