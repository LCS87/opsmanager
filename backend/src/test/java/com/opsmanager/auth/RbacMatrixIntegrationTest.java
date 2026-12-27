package com.opsmanager.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.opsmanager.support.AbstractApiIntegrationTest;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Matriz RBAC ponta a ponta (docs/05, seção 3): para cada endpoint do M1, verifica o status HTTP
 * esperado para cada um dos cinco papéis, além da rejeição de requisições sem autenticação.
 */
class RbacMatrixIntegrationTest extends AbstractApiIntegrationTest {

    private record RoleSession(String role, String token) {}

    @Test
    void matrizDePermissoesPorPapelNosEndpointsDoM1() throws Exception {
        String suffix = uniqueSuffix();
        String adminEmail = uniqueEmail("rbac-admin");
        String adminName = "Admin RBAC";
        JsonNode admin = register("RBAC " + suffix, adminName, adminEmail);
        String adminToken = admin.get("accessToken").asText();
        String organizationId = admin.get("activeOrganization").get("id").asText();
        String departmentId = createDepartment(adminToken, "RBAC Dept " + suffix);
        String deleteDepartmentId = createDepartment(adminToken, "RBAC Delete " + suffix);
        String invitationForDelete =
                createInvitation(adminToken, uniqueEmail("rbac-del"), "REQUESTER", null)
                        .get("id")
                        .asText();

        String managerEmail = uniqueEmail("rbac-mgr");
        String agentEmail = uniqueEmail("rbac-agt");
        String requesterEmail = uniqueEmail("rbac-req");
        String auditorEmail = uniqueEmail("rbac-aud");
        JsonNode manager =
                inviteAndLogin(adminToken, managerEmail, "MANAGER", null, "Gerente RBAC");
        JsonNode agent = inviteAndLogin(adminToken, agentEmail, "AGENT", null, "Agente RBAC");
        JsonNode requester =
                inviteAndLogin(adminToken, requesterEmail, "REQUESTER", null, "Solicitante RBAC");
        JsonNode auditor =
                inviteAndLogin(adminToken, auditorEmail, "AUDITOR", null, "Auditor RBAC");

        List<RoleSession> sessions =
                List.of(
                        new RoleSession("ORG_ADMIN", adminToken),
                        new RoleSession("MANAGER", manager.get("accessToken").asText()),
                        new RoleSession("AGENT", agent.get("accessToken").asText()),
                        new RoleSession("REQUESTER", requester.get("accessToken").asText()),
                        new RoleSession("AUDITOR", auditor.get("accessToken").asText()));

        String requesterMembershipId = memberIdByEmail(adminToken, requesterEmail);

        MvcResult auditList =
                mockMvc.perform(
                                get("/api/v1/audit-logs")
                                        .header("Authorization", bearer(adminToken)))
                        .andExpect(status().isOk())
                        .andReturn();
        long someAuditId = body(auditList).get("content").get(0).get("id").asLong();

        String updateOrgJson = toJson(Map.of("name", "RBAC Renovada " + suffix));
        String slaJson = toJson(Map.of("responseMinutes", 481, "resolutionMinutes", 2881));
        String memberJson = toJson(Map.of("departmentId", departmentId));

        for (RoleSession session : sessions) {
            String role = session.role();
            String token = session.token();
            boolean isAdmin = role.equals("ORG_ADMIN");

            // Usuário atual, organização e SLA: leitura para todos.
            expect(
                    "GET /users/me",
                    role,
                    200,
                    get("/api/v1/users/me").header("Authorization", bearer(token)));
            expect(
                    "GET /organization",
                    role,
                    200,
                    get("/api/v1/organization").header("Authorization", bearer(token)));
            expect(
                    "PATCH /organization",
                    role,
                    isAdmin ? 200 : 403,
                    patch("/api/v1/organization")
                            .header("Authorization", bearer(token))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(updateOrgJson));
            expect(
                    "GET /organization/sla-policies",
                    role,
                    200,
                    get("/api/v1/organization/sla-policies")
                            .header("Authorization", bearer(token)));
            expect(
                    "PUT /organization/sla-policies/LOW",
                    role,
                    isAdmin || role.equals("MANAGER") ? 200 : 403,
                    put("/api/v1/organization/sla-policies/LOW")
                            .header("Authorization", bearer(token))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(slaJson));

            // Departamentos: leitura para todos; criação ADMIN/MANAGER; alteração/exclusão ADMIN.
            expect(
                    "GET /departments",
                    role,
                    200,
                    get("/api/v1/departments").header("Authorization", bearer(token)));
            expect(
                    "POST /departments",
                    role,
                    isAdmin || role.equals("MANAGER") ? 201 : 403,
                    post("/api/v1/departments")
                            .header("Authorization", bearer(token))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(toJson(Map.of("name", "RBAC Dept " + role + " " + suffix))));
            expect(
                    "PATCH /departments/{id}",
                    role,
                    isAdmin ? 200 : 403,
                    patch("/api/v1/departments/{id}", departmentId)
                            .header("Authorization", bearer(token))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(
                                    toJson(
                                            Map.of(
                                                    "name",
                                                    "RBAC Dept Renomeado "
                                                            + role
                                                            + " "
                                                            + suffix))));
            expect(
                    "DELETE /departments/{id}",
                    role,
                    isAdmin ? 204 : 403,
                    delete("/api/v1/departments/{id}", deleteDepartmentId)
                            .header("Authorization", bearer(token)));

            // Membros: ADMIN lista/altera; MANAGER e AUDITOR apenas listam (auditoria de leitura).
            boolean canListMembers = isAdmin || role.equals("MANAGER") || role.equals("AUDITOR");
            expect(
                    "GET /members",
                    role,
                    canListMembers ? 200 : 403,
                    get("/api/v1/members").header("Authorization", bearer(token)));
            expect(
                    "PATCH /members/{id}",
                    role,
                    isAdmin ? 200 : 403,
                    patch("/api/v1/members/{id}", requesterMembershipId)
                            .header("Authorization", bearer(token))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(memberJson));

            // Convites: exclusivos de ORG_ADMIN.
            expect(
                    "GET /invitations",
                    role,
                    isAdmin ? 200 : 403,
                    get("/api/v1/invitations").header("Authorization", bearer(token)));
            expect(
                    "POST /invitations",
                    role,
                    isAdmin ? 201 : 403,
                    post("/api/v1/invitations")
                            .header("Authorization", bearer(token))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(
                                    toJson(
                                            Map.of(
                                                    "email",
                                                    uniqueEmail("rbac-inv-" + role),
                                                    "role",
                                                    "AGENT"))));
            expect(
                    "DELETE /invitations/{id}",
                    role,
                    isAdmin ? 204 : 403,
                    delete("/api/v1/invitations/{id}", invitationForDelete)
                            .header("Authorization", bearer(token)));

            // Auditoria: ADMIN e AUDITOR.
            boolean canReadAudit = isAdmin || role.equals("AUDITOR");
            expect(
                    "GET /audit-logs",
                    role,
                    canReadAudit ? 200 : 403,
                    get("/api/v1/audit-logs").header("Authorization", bearer(token)));
            expect(
                    "GET /audit-logs/{id}",
                    role,
                    canReadAudit ? 200 : 403,
                    get("/api/v1/audit-logs/{id}", someAuditId)
                            .header("Authorization", bearer(token)));
        }

        // Sessões emitidas para todos os papéis continuam válidas na própria organização.
        for (RoleSession session : sessions) {
            expect(
                    "GET /auth/me",
                    session.role(),
                    200,
                    get("/api/v1/auth/me").header("Authorization", bearer(session.token())));
        }
        assertThat(organizationId).isNotBlank();
    }

    @Test
    void endpointsProtegidosRejeitamRequisicoesSemToken() throws Exception {
        String json = toJson(Map.of("organizationId", "00000000-0000-0000-0000-000000000000"));
        List<MockHttpServletRequestBuilder> protectedRequests =
                List.of(
                        get("/api/v1/auth/me"),
                        post("/api/v1/auth/logout")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("refreshToken", "x"))),
                        post("/api/v1/auth/switch-organization")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json),
                        get("/api/v1/users/me"),
                        patch("/api/v1/users/me")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("name", "Sem Token"))),
                        post("/api/v1/users/me/change-password")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        toJson(
                                                Map.of(
                                                        "currentPassword", "x",
                                                        "newPassword", "y"))),
                        get("/api/v1/organization"),
                        patch("/api/v1/organization")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("name", "Sem Token"))),
                        get("/api/v1/organization/sla-policies"),
                        put("/api/v1/organization/sla-policies/HIGH")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        toJson(
                                                Map.of(
                                                        "responseMinutes", 10,
                                                        "resolutionMinutes", 60))),
                        get("/api/v1/departments"),
                        post("/api/v1/departments")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("name", "Sem Token"))),
                        patch("/api/v1/departments/{id}", "00000000-0000-0000-0000-000000000000")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("name", "Sem Token"))),
                        delete("/api/v1/departments/{id}", "00000000-0000-0000-0000-000000000000"),
                        get("/api/v1/members"),
                        patch("/api/v1/members/{id}", "00000000-0000-0000-0000-000000000000")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("status", "DISABLED"))),
                        get("/api/v1/invitations"),
                        post("/api/v1/invitations")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("email", "x@example.com", "role", "AGENT"))),
                        delete("/api/v1/invitations/{id}", "00000000-0000-0000-0000-000000000000"),
                        get("/api/v1/audit-logs"),
                        get("/api/v1/audit-logs/{id}", 1L));

        for (MockHttpServletRequestBuilder request : protectedRequests) {
            MvcResult result = mockMvc.perform(request).andReturn();
            int status = result.getResponse().getStatus();
            String content = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
            assertThat(status)
                    .withFailMessage(
                            "Esperado 401 para %s, obtido %d: %s", request, status, content)
                    .isEqualTo(401);
            assertThat(content).contains("UNAUTHENTICATED");
        }
    }

    private void expect(
            String label, String role, int expectedStatus, MockHttpServletRequestBuilder request)
            throws Exception {
        MvcResult result = mockMvc.perform(request).andReturn();
        int actual = result.getResponse().getStatus();
        if (actual != expectedStatus) {
            throw new AssertionError(
                    label
                            + " como "
                            + role
                            + ": esperado "
                            + expectedStatus
                            + " mas obtido "
                            + actual
                            + " - "
                            + result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        }
    }

    private String memberIdByEmail(String adminToken, String email) throws Exception {
        MvcResult result =
                mockMvc.perform(
                                get("/api/v1/members")
                                        .param("q", email)
                                        .header("Authorization", bearer(adminToken)))
                        .andExpect(status().isOk())
                        .andReturn();
        return body(result).get("content").get(0).get("id").asText();
    }
}
