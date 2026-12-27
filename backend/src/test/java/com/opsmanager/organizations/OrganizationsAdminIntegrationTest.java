package com.opsmanager.organizations;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.opsmanager.support.AbstractApiIntegrationTest;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Testes de integração de configurações da organização, SLA, departamentos, isolamento multi-tenant
 * e trilha de auditoria (ORG-01, ORG-02, SEC-02 e AUD-01).
 */
class OrganizationsAdminIntegrationTest extends AbstractApiIntegrationTest {

    @Test
    void organizationGetEPatchComAuditoriaEValidacoes() throws Exception {
        String suffix = uniqueSuffix();
        String adminEmail = uniqueEmail("org");
        String adminName = "Admin Config";
        JsonNode admin = register("Config " + suffix, adminName, adminEmail);
        String adminToken = admin.get("accessToken").asText();
        String orgId = admin.get("activeOrganization").get("id").asText();
        String originalName = admin.get("activeOrganization").get("name").asText();
        JsonNode agent =
                inviteAndLogin(
                        adminToken, uniqueEmail("org-agent"), "AGENT", null, "Agente Config");

        mockMvc.perform(get("/api/v1/organization").header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(orgId))
                .andExpect(jsonPath("$.name").value(originalName))
                .andExpect(jsonPath("$.slug").value("config-" + suffix))
                .andExpect(jsonPath("$.timezone").value("America/Sao_Paulo"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        mockMvc.perform(
                        patch("/api/v1/organization")
                                .header("Authorization", bearer(adminToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        toJson(
                                                Map.of(
                                                        "name", "Config Renovada",
                                                        "document", "529.982.247-25",
                                                        "timezone", "UTC"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Config Renovada"))
                .andExpect(jsonPath("$.document").value("52998224725"))
                .andExpect(jsonPath("$.timezone").value("UTC"))
                .andExpect(jsonPath("$.slug").value("config-" + suffix));

        mockMvc.perform(
                        patch("/api/v1/organization")
                                .header("Authorization", bearer(adminToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("timezone", "Marte/Phobos"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BUSINESS_RULE_VIOLATION"))
                .andExpect(jsonPath("$.detail", containsString("Fuso horário inválido")));

        mockMvc.perform(
                        patch("/api/v1/organization")
                                .header("Authorization", bearer(adminToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("document", "123"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BUSINESS_RULE_VIOLATION"))
                .andExpect(jsonPath("$.detail", containsString("Documento inválido")));

        mockMvc.perform(
                        patch("/api/v1/organization")
                                .header("Authorization", bearer(adminToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("name", "   "))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BUSINESS_RULE_VIOLATION"));

        mockMvc.perform(
                        patch("/api/v1/organization")
                                .header("Authorization", bearer(agent.get("accessToken").asText()))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("name", "Hack"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        MvcResult audit =
                mockMvc.perform(
                                get("/api/v1/audit-logs")
                                        .param("action", "ORGANIZATION_UPDATED")
                                        .header("Authorization", bearer(adminToken)))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.totalElements").value(1))
                        .andExpect(jsonPath("$.content[0].actorEmail").value(adminEmail))
                        .andExpect(
                                jsonPath("$.content[0].actorId")
                                        .value(admin.get("user").get("id").asText()))
                        .andReturn();
        long auditId = body(audit).get("content").get(0).get("id").asLong();
        mockMvc.perform(
                        get("/api/v1/audit-logs/{id}", auditId)
                                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.beforeState.name").value(originalName))
                .andExpect(jsonPath("$.afterState.name").value("Config Renovada"))
                .andExpect(jsonPath("$.beforeState.timezone").value("America/Sao_Paulo"))
                .andExpect(jsonPath("$.afterState.timezone").value("UTC"));
    }

    @Test
    void slaPoliciesPermitemAdminEManagerEValidamRegras() throws Exception {
        JsonNode admin = register("SLA " + uniqueSuffix(), "Admin SLA", uniqueEmail("sla"));
        String adminToken = admin.get("accessToken").asText();
        JsonNode manager =
                inviteAndLogin(adminToken, uniqueEmail("sla-mgr"), "MANAGER", null, "Gerente SLA");
        JsonNode agent =
                inviteAndLogin(adminToken, uniqueEmail("sla-agt"), "AGENT", null, "Agente SLA");
        String managerToken = manager.get("accessToken").asText();

        mockMvc.perform(
                        put("/api/v1/organization/sla-policies/HIGH")
                                .header("Authorization", bearer(managerToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        toJson(
                                                Map.of(
                                                        "responseMinutes",
                                                        15,
                                                        "resolutionMinutes",
                                                        120))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.priority").value("HIGH"))
                .andExpect(jsonPath("$.responseMinutes").value(15))
                .andExpect(jsonPath("$.resolutionMinutes").value(120))
                .andExpect(jsonPath("$.updatedBy").value(manager.get("user").get("id").asText()));

        mockMvc.perform(
                        get("/api/v1/organization/sla-policies")
                                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[1].priority").value("HIGH"))
                .andExpect(jsonPath("$[1].responseMinutes").value(15))
                .andExpect(jsonPath("$[1].resolutionMinutes").value(120))
                .andExpect(jsonPath("$[0].responseMinutes").value(30));

        mockMvc.perform(
                        put("/api/v1/organization/sla-policies/LOW")
                                .header("Authorization", bearer(agent.get("accessToken").asText()))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        toJson(
                                                Map.of(
                                                        "responseMinutes",
                                                        10,
                                                        "resolutionMinutes",
                                                        60))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        mockMvc.perform(
                        put("/api/v1/organization/sla-policies/HIGH")
                                .header("Authorization", bearer(adminToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        toJson(
                                                Map.of(
                                                        "responseMinutes",
                                                        200,
                                                        "resolutionMinutes",
                                                        100))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BUSINESS_RULE_VIOLATION"))
                .andExpect(jsonPath("$.detail", containsString("maior ou igual")));

        mockMvc.perform(
                        put("/api/v1/organization/sla-policies/HIGH")
                                .header("Authorization", bearer(adminToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        toJson(
                                                Map.of(
                                                        "responseMinutes",
                                                        0,
                                                        "resolutionMinutes",
                                                        100))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[0].field").value("responseMinutes"));

        mockMvc.perform(
                        put("/api/v1/organization/sla-policies/HIGH")
                                .header("Authorization", bearer(adminToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("responseMinutes", 10))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[*].field", hasItem("resolutionMinutes")));

        mockMvc.perform(
                        put("/api/v1/organization/sla-policies/URGENT")
                                .header("Authorization", bearer(adminToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        toJson(
                                                Map.of(
                                                        "responseMinutes",
                                                        10,
                                                        "resolutionMinutes",
                                                        60))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BUSINESS_RULE_VIOLATION"))
                .andExpect(jsonPath("$.detail", containsString("Prioridade inválida")));

        MvcResult audit =
                mockMvc.perform(
                                get("/api/v1/audit-logs")
                                        .param("action", "SLA_POLICY_UPDATED")
                                        .header("Authorization", bearer(adminToken)))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.totalElements").value(1))
                        .andExpect(
                                jsonPath("$.content[0].actorId")
                                        .value(manager.get("user").get("id").asText()))
                        .andReturn();
        long auditId = body(audit).get("content").get(0).get("id").asLong();
        mockMvc.perform(
                        get("/api/v1/audit-logs/{id}", auditId)
                                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.beforeState.responseMinutes").value(60))
                .andExpect(jsonPath("$.beforeState.resolutionMinutes").value(480))
                .andExpect(jsonPath("$.afterState.responseMinutes").value(15))
                .andExpect(jsonPath("$.afterState.resolutionMinutes").value(120));
    }

    @Test
    void departamentosCrudRegrasEValidacoes() throws Exception {
        String suffix = uniqueSuffix();
        JsonNode admin = register("Deptos " + suffix, "Admin Deptos", uniqueEmail("dep"));
        String adminToken = admin.get("accessToken").asText();
        JsonNode manager =
                inviteAndLogin(
                        adminToken, uniqueEmail("dep-mgr"), "MANAGER", null, "Gerente Deptos");
        JsonNode agent =
                inviteAndLogin(adminToken, uniqueEmail("dep-agt"), "AGENT", null, "Agente Deptos");
        String managerToken = manager.get("accessToken").asText();
        String agentToken = agent.get("accessToken").asText();

        String deptName = "Manutenção " + suffix;
        MvcResult created =
                mockMvc.perform(
                                post("/api/v1/departments")
                                        .header("Authorization", bearer(adminToken))
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(toJson(Map.of("name", deptName))))
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.name").value(deptName))
                        .andExpect(jsonPath("$.active").value(true))
                        .andReturn();
        JsonNode dept = body(created);
        String deptId = dept.get("id").asText();
        assertThat(created.getResponse().getHeader("Location"))
                .isEqualTo("/api/v1/departments/" + deptId);

        mockMvc.perform(
                        post("/api/v1/departments")
                                .header("Authorization", bearer(adminToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("name", deptName.toUpperCase()))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"))
                .andExpect(jsonPath("$.detail", containsString("Já existe um departamento")));

        String secondName = "Predial " + suffix;
        MvcResult managerCreated =
                mockMvc.perform(
                                post("/api/v1/departments")
                                        .header("Authorization", bearer(managerToken))
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(toJson(Map.of("name", secondName))))
                        .andExpect(status().isCreated())
                        .andReturn();
        String secondId = body(managerCreated).get("id").asText();

        mockMvc.perform(
                        post("/api/v1/departments")
                                .header("Authorization", bearer(agentToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("name", "Proibido " + suffix))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        mockMvc.perform(
                        post("/api/v1/departments")
                                .header("Authorization", bearer(adminToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("name", " "))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[0].field").value("name"));

        mockMvc.perform(get("/api/v1/departments").header("Authorization", bearer(agentToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem(deptId)))
                .andExpect(jsonPath("$[*].id", hasItem(secondId)));

        mockMvc.perform(
                        get("/api/v1/departments")
                                .param("active", "true")
                                .param("q", "manuten")
                                .header("Authorization", bearer(agentToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(deptId));

        mockMvc.perform(
                        patch("/api/v1/departments/{id}", deptId)
                                .header("Authorization", bearer(managerToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("name", "Renomeado"))))
                .andExpect(status().isForbidden());

        mockMvc.perform(
                        patch("/api/v1/departments/{id}", deptId)
                                .header("Authorization", bearer(adminToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BUSINESS_RULE_VIOLATION"));

        mockMvc.perform(
                        patch("/api/v1/departments/{id}", deptId)
                                .header("Authorization", bearer(adminToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("name", secondName))))
                .andExpect(status().isConflict());

        String newName = "Manutenção Renovada " + suffix;
        mockMvc.perform(
                        patch("/api/v1/departments/{id}", deptId)
                                .header("Authorization", bearer(adminToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("name", newName))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(newName));

        MvcResult updatedAudit =
                mockMvc.perform(
                                get("/api/v1/audit-logs")
                                        .param("action", "DEPARTMENT_UPDATED")
                                        .header("Authorization", bearer(adminToken)))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.totalElements").value(1))
                        .andExpect(jsonPath("$.content[0].entityType").value("Department"))
                        .andExpect(jsonPath("$.content[0].entityId").value(deptId))
                        .andReturn();
        long updatedAuditId = body(updatedAudit).get("content").get(0).get("id").asLong();
        mockMvc.perform(
                        get("/api/v1/audit-logs/{id}", updatedAuditId)
                                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.beforeState.name").value(deptName))
                .andExpect(jsonPath("$.afterState.name").value(newName));

        mockMvc.perform(
                        delete("/api/v1/departments/{id}", deptId)
                                .header("Authorization", bearer(managerToken)))
                .andExpect(status().isForbidden());

        mockMvc.perform(
                        delete("/api/v1/departments/{id}", deptId)
                                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isNoContent());

        mockMvc.perform(
                        get("/api/v1/departments")
                                .param("active", "false")
                                .header("Authorization", bearer(agentToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem(deptId)))
                .andExpect(jsonPath("$[*].id", not(hasItem(secondId))));

        mockMvc.perform(
                        get("/api/v1/audit-logs")
                                .param("action", "DEPARTMENT_DEACTIVATED")
                                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].entityId").value(deptId));

        mockMvc.perform(
                        patch("/api/v1/departments/{id}", deptId)
                                .header("Authorization", bearer(adminToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("active", true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true));

        mockMvc.perform(
                        get("/api/v1/audit-logs")
                                .param("action", "DEPARTMENT_UPDATED")
                                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2));

        mockMvc.perform(
                        delete("/api/v1/departments/{id}", deptId)
                                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isNoContent());
        mockMvc.perform(
                        delete("/api/v1/departments/{id}", deptId)
                                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isNoContent());
        mockMvc.perform(
                        get("/api/v1/audit-logs")
                                .param("action", "DEPARTMENT_DEACTIVATED")
                                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2));

        mockMvc.perform(
                        patch("/api/v1/departments/{id}", UUID.randomUUID())
                                .header("Authorization", bearer(adminToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("name", "Nada"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
    }

    @Test
    void departamentoComMembroAtivoNaoPodeSerDesativado() throws Exception {
        JsonNode admin = register("Campo " + uniqueSuffix(), "Admin Campo", uniqueEmail("campo"));
        String adminToken = admin.get("accessToken").asText();
        String deptId = createDepartment(adminToken, "Campo " + uniqueSuffix());
        String agentEmail = uniqueEmail("campo-agent");
        inviteAndLogin(adminToken, agentEmail, "AGENT", deptId, "Agente Campo");
        String membershipId = memberIdByEmail(adminToken, agentEmail);

        mockMvc.perform(
                        delete("/api/v1/departments/{id}", deptId)
                                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"))
                .andExpect(jsonPath("$.detail", containsString("membros ativos")));

        mockMvc.perform(
                        patch("/api/v1/departments/{id}", deptId)
                                .header("Authorization", bearer(adminToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("active", false))))
                .andExpect(status().isConflict());

        mockMvc.perform(
                        patch("/api/v1/members/{id}", membershipId)
                                .header("Authorization", bearer(adminToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("status", "DISABLED"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DISABLED"));

        mockMvc.perform(
                        delete("/api/v1/departments/{id}", deptId)
                                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isNoContent());
    }

    @Test
    void isolamentoEntreTenantsEmLeituraEscritaEListagens() throws Exception {
        String suffix = uniqueSuffix();
        String emailA = uniqueEmail("tenant-a");
        String emailB = uniqueEmail("tenant-b");
        JsonNode adminA = register("Tenant Alfa " + suffix, "Admin Alfa", emailA);
        JsonNode adminB = register("Tenant Beta " + suffix, "Admin Beta", emailB);
        String tokenA = adminA.get("accessToken").asText();
        String tokenB = adminB.get("accessToken").asText();
        String orgA = adminA.get("activeOrganization").get("id").asText();
        String orgB = adminB.get("activeOrganization").get("id").asText();

        String deptA = createDepartment(tokenA, "Exclusivo Alfa " + suffix);
        String deptB = createDepartment(tokenB, "Exclusivo Beta " + suffix);
        String agentAEmail = uniqueEmail("ag-a");
        inviteAndLogin(tokenA, agentAEmail, "AGENT", deptA, "Agente Alfa");
        String memberAId = memberIdByEmail(tokenA, agentAEmail);
        JsonNode invitationA = createInvitation(tokenA, uniqueEmail("conv-a"), "REQUESTER", null);
        String invitationAId = invitationA.get("id").asText();

        // B nunca enxerga dados de A em listagens.
        mockMvc.perform(get("/api/v1/organization").header("Authorization", bearer(tokenB)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(orgB))
                .andExpect(jsonPath("$.name").value("Tenant Beta " + suffix));

        mockMvc.perform(get("/api/v1/departments").header("Authorization", bearer(tokenB)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem(deptB)))
                .andExpect(jsonPath("$[*].id", not(hasItem(deptA))));

        mockMvc.perform(get("/api/v1/members").header("Authorization", bearer(tokenB)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].email").value(emailB))
                .andExpect(jsonPath("$.content[*].email", not(hasItem(agentAEmail))));

        mockMvc.perform(get("/api/v1/invitations").header("Authorization", bearer(tokenB)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // Escritas de B em recursos de A respondem 404 (sem enumeração).
        mockMvc.perform(
                        patch("/api/v1/departments/{id}", deptA)
                                .header("Authorization", bearer(tokenB))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("name", "Hackeado"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

        mockMvc.perform(
                        delete("/api/v1/departments/{id}", deptA)
                                .header("Authorization", bearer(tokenB)))
                .andExpect(status().isNotFound());

        mockMvc.perform(
                        patch("/api/v1/members/{id}", memberAId)
                                .header("Authorization", bearer(tokenB))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("status", "DISABLED"))))
                .andExpect(status().isNotFound());

        mockMvc.perform(
                        delete("/api/v1/invitations/{id}", invitationAId)
                                .header("Authorization", bearer(tokenB)))
                .andExpect(status().isNotFound());

        // Auditoria de A não aparece na listagem de B e não é acessível por id.
        mockMvc.perform(get("/api/v1/audit-logs").header("Authorization", bearer(tokenB)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].actorEmail", not(hasItem(emailA))))
                .andExpect(jsonPath("$.content[*].actorEmail", not(hasItem(agentAEmail))));

        MvcResult auditA =
                mockMvc.perform(
                                get("/api/v1/audit-logs")
                                        .param("action", "DEPARTMENT_CREATED")
                                        .header("Authorization", bearer(tokenA)))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.totalElements").value(1))
                        .andReturn();
        long auditAId = body(auditA).get("content").get(0).get("id").asLong();
        mockMvc.perform(
                        get("/api/v1/audit-logs/{id}", auditAId)
                                .header("Authorization", bearer(tokenB)))
                .andExpect(status().isNotFound());

        // Troca para organização sem membership é negada.
        mockMvc.perform(
                        post("/api/v1/auth/switch-organization")
                                .header("Authorization", bearer(tokenB))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("organizationId", orgA))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        // Aceite de convite de A cria membership apenas em A.
        String invitedEmail = uniqueEmail("novo-a");
        JsonNode invitation = createInvitation(tokenA, invitedEmail, "REQUESTER", deptA);
        assertThat(
                        acceptInvitationRaw(
                                        invitation.get("token").asText(),
                                        "Novo Alfa",
                                        DEFAULT_PASSWORD)
                                .getResponse()
                                .getStatus())
                .isEqualTo(200);
        JsonNode logged = login(invitedEmail, DEFAULT_PASSWORD);
        assertThat(logged.get("organizations")).hasSize(1);
        assertThat(logged.get("activeOrganization").get("id").asText()).isEqualTo(orgA);

        // A permanece intacta após as tentativas de B.
        mockMvc.perform(
                        get("/api/v1/departments")
                                .param("q", "Exclusivo Alfa")
                                .header("Authorization", bearer(tokenA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(deptA))
                .andExpect(jsonPath("$[0].name").value("Exclusivo Alfa " + suffix))
                .andExpect(jsonPath("$[0].active").value(true));

        mockMvc.perform(get("/api/v1/members").header("Authorization", bearer(tokenA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3));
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
