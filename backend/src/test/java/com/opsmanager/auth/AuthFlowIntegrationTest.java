package com.opsmanager.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.opsmanager.support.AbstractApiIntegrationTest;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MvcResult;

/** Testes de integração do fluxo de autenticação (AUTH-01 a AUTH-05 e SEC-02). */
class AuthFlowIntegrationTest extends AbstractApiIntegrationTest {

    @Autowired private JdbcTemplate jdbcTemplate;

    @Test
    void registroCriaOrganizacaoAdminSlaPadraoTokensEAuditoria() throws Exception {
        String email = uniqueEmail("ana");
        String ip = uniqueIp();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("organizationName", "Acme Ltda");
        payload.put("document", "11.222.333/0001-81");
        payload.put("adminName", "Ana Souza");
        payload.put("adminEmail", email);
        payload.put("password", DEFAULT_PASSWORD);

        MvcResult result =
                mockMvc.perform(
                                post("/api/v1/auth/register")
                                        .header("X-Forwarded-For", ip)
                                        .header("X-Request-Id", "req-register-1")
                                        .header("User-Agent", "OpsManagerTest/1.0")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(toJson(payload)))
                        .andExpect(status().isCreated())
                        .andExpect(header().string("Location", "/api/v1/auth/me"))
                        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                        .andExpect(jsonPath("$.accessToken").value(notNullValue()))
                        .andExpect(jsonPath("$.refreshToken").value(notNullValue()))
                        .andExpect(jsonPath("$.expiresIn").value(900))
                        .andExpect(jsonPath("$.user.email").value(email))
                        .andExpect(jsonPath("$.user.name").value("Ana Souza"))
                        .andExpect(jsonPath("$.user.id").value(notNullValue()))
                        .andExpect(jsonPath("$.activeOrganization.name").value("Acme Ltda"))
                        .andExpect(jsonPath("$.activeOrganization.role").value("ORG_ADMIN"))
                        .andExpect(jsonPath("$.organizations", hasSize(1)))
                        .andReturn();
        JsonNode auth = body(result);
        String accessToken = auth.get("accessToken").asText();

        JsonNode claims = jwtPayload(accessToken);
        assertThat(claims.get("iss").asText()).isEqualTo("opsmanager-api");
        JsonNode audience = claims.get("aud");
        String audienceValue = audience.isArray() ? audience.get(0).asText() : audience.asText();
        assertThat(audienceValue).isEqualTo("opsmanager-web");
        assertThat(claims.get("sub").asText()).isEqualTo(auth.get("user").get("id").asText());
        assertThat(claims.get("org").asText())
                .isEqualTo(auth.get("activeOrganization").get("id").asText());
        assertThat(claims.get("role").asText()).isEqualTo("ORG_ADMIN");
        assertThat(claims.get("name").asText()).isEqualTo("Ana Souza");
        assertThat(claims.get("jti").asText()).isNotBlank();
        assertThat(claims.get("exp").asLong()).isGreaterThan(claims.get("iat").asLong());

        mockMvc.perform(get("/api/v1/auth/me").header("Authorization", bearer(accessToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.email").value(email))
                .andExpect(
                        jsonPath("$.activeOrganization.id")
                                .value(auth.get("activeOrganization").get("id").asText()))
                .andExpect(jsonPath("$.activeOrganization.role").value("ORG_ADMIN"))
                .andExpect(jsonPath("$.organizations", hasSize(1)));

        mockMvc.perform(get("/api/v1/organization").header("Authorization", bearer(accessToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Acme Ltda"))
                .andExpect(jsonPath("$.slug").value("acme-ltda"))
                .andExpect(jsonPath("$.document").value("11222333000181"))
                .andExpect(jsonPath("$.timezone").value("America/Sao_Paulo"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        mockMvc.perform(
                        get("/api/v1/organization/sla-policies")
                                .header("Authorization", bearer(accessToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[0].priority").value("CRITICAL"))
                .andExpect(jsonPath("$[0].responseMinutes").value(30))
                .andExpect(jsonPath("$[0].resolutionMinutes").value(240))
                .andExpect(jsonPath("$[1].priority").value("HIGH"))
                .andExpect(jsonPath("$[1].responseMinutes").value(60))
                .andExpect(jsonPath("$[1].resolutionMinutes").value(480))
                .andExpect(jsonPath("$[2].priority").value("MEDIUM"))
                .andExpect(jsonPath("$[2].responseMinutes").value(240))
                .andExpect(jsonPath("$[2].resolutionMinutes").value(1440))
                .andExpect(jsonPath("$[3].priority").value("LOW"))
                .andExpect(jsonPath("$[3].responseMinutes").value(480))
                .andExpect(jsonPath("$[3].resolutionMinutes").value(2880));

        MvcResult auditResult =
                mockMvc.perform(
                                get("/api/v1/audit-logs")
                                        .param("action", "USER_REGISTERED")
                                        .header("Authorization", bearer(accessToken)))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.totalElements").value(1))
                        .andExpect(jsonPath("$.content[0].action").value("USER_REGISTERED"))
                        .andExpect(jsonPath("$.content[0].actorEmail").value(email))
                        .andExpect(jsonPath("$.content[0].entityType").value("User"))
                        .andReturn();
        long auditId = body(auditResult).get("content").get(0).get("id").asLong();
        MvcResult detail =
                mockMvc.perform(
                                get("/api/v1/audit-logs/{id}", auditId)
                                        .header("Authorization", bearer(accessToken)))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.action").value("USER_REGISTERED"))
                        .andExpect(jsonPath("$.ipAddress").value(ip))
                        .andExpect(jsonPath("$.userAgent").value("OpsManagerTest/1.0"))
                        .andExpect(jsonPath("$.correlationId").value("req-register-1"))
                        .andExpect(jsonPath("$.afterState.email").value(email))
                        .andExpect(jsonPath("$.afterState.name").value("Ana Souza"))
                        .andReturn();
        String detailJson = detail.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(detailJson).doesNotContain(DEFAULT_PASSWORD).doesNotContain("password");

        mockMvc.perform(
                        get("/api/v1/audit-logs")
                                .param("action", "ORGANIZATION_CREATED")
                                .header("Authorization", bearer(accessToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].actorEmail").value(email));
    }

    @Test
    void registroValidaDuplicidadeDocumentoESenhaEMantemAtomicidade() throws Exception {
        String email = uniqueEmail("bia");
        assertThat(
                        registerRaw("Beta SA", VALID_CNPJ, "Bia", email, DEFAULT_PASSWORD)
                                .getResponse()
                                .getStatus())
                .isEqualTo(201);

        mockMvc.perform(
                        post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        toJson(
                                                Map.of(
                                                        "organizationName",
                                                        "Outra SA",
                                                        "adminName",
                                                        "Bia",
                                                        "adminEmail",
                                                        email,
                                                        "password",
                                                        DEFAULT_PASSWORD))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.code").value("CONFLICT"))
                .andExpect(jsonPath("$.detail").value("E-mail já cadastrado."));

        String emailRollback = uniqueEmail("caio");
        MvcResult invalidDocument =
                registerRaw("Gama SA", "12345678901", "Caio", emailRollback, DEFAULT_PASSWORD);
        assertThat(invalidDocument.getResponse().getStatus()).isEqualTo(400);
        assertThat(body(invalidDocument).get("code").asText()).isEqualTo("BUSINESS_RULE_VIOLATION");
        assertThat(body(invalidDocument).get("detail").asText()).contains("Documento inválido");

        MvcResult retryWithValidDocument =
                registerRaw("Gama SA", VALID_CPF, "Caio", emailRollback, DEFAULT_PASSWORD);
        assertThat(retryWithValidDocument.getResponse().getStatus()).isEqualTo(201);
        assertThat(body(retryWithValidDocument).get("user").get("email").asText())
                .isEqualTo(emailRollback);

        mockMvc.perform(
                        post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        toJson(
                                                Map.of(
                                                        "organizationName", "Delta SA",
                                                        "adminName", "Duda",
                                                        "adminEmail", uniqueEmail("duda"),
                                                        "password", "Fraca123"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[*].field", hasItem("password")));

        mockMvc.perform(
                        post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        toJson(
                                                Map.of(
                                                        "organizationName", "Delta SA",
                                                        "adminName", "Duda",
                                                        "adminEmail", "nao-e-email",
                                                        "password", DEFAULT_PASSWORD))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[*].field", hasItem("adminEmail")));

        mockMvc.perform(
                        post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        toJson(
                                                Map.of(
                                                        "adminName",
                                                        "Duda",
                                                        "adminEmail",
                                                        uniqueEmail("duda"),
                                                        "password",
                                                        DEFAULT_PASSWORD))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[*].field", hasItem("organizationName")));
    }

    @Test
    void registroGeraSlugUnicoQuandoNomeSeRepete() throws Exception {
        String suffix = uniqueSuffix();
        String baseName = "Espaço " + suffix;
        String expectedSlug = "espaco-" + suffix;

        JsonNode first = register(baseName, "Admin Um", uniqueEmail("slug1"));
        JsonNode second = register(baseName, "Admin Dois", uniqueEmail("slug2"));

        assertThat(slugOf(first)).isEqualTo(expectedSlug);
        assertThat(slugOf(second)).isEqualTo(expectedSlug + "-2");
        assertThat(first.get("activeOrganization").get("id").asText())
                .isNotEqualTo(second.get("activeOrganization").get("id").asText());
    }

    @Test
    void loginRetornaClaimsECredenciaisInvalidasRespondem401Generico() throws Exception {
        String email = uniqueEmail("dora");
        register("Dora Serviços", "Dora", email);

        MvcResult loginResult = loginRaw(email.toUpperCase(), DEFAULT_PASSWORD, uniqueIp());
        assertThat(loginResult.getResponse().getStatus()).isEqualTo(200);
        JsonNode auth = body(loginResult);
        assertThat(auth.get("accessToken").asText()).isNotBlank();
        assertThat(auth.get("refreshToken").asText()).isNotBlank();
        assertThat(auth.get("expiresIn").asLong()).isEqualTo(900);
        assertThat(auth.get("organizations")).hasSize(1);
        JsonNode claims = jwtPayload(auth.get("accessToken").asText());
        assertThat(claims.get("sub").asText()).isEqualTo(auth.get("user").get("id").asText());
        assertThat(claims.get("role").asText()).isEqualTo("ORG_ADMIN");

        MvcResult wrongPassword = loginRaw(email, "OutraSenha!2026", uniqueIp());
        assertThat(wrongPassword.getResponse().getStatus()).isEqualTo(401);
        assertThat(wrongPassword.getResponse().getContentType())
                .startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        JsonNode wrongBody = body(wrongPassword);
        assertThat(wrongBody.get("code").asText()).isEqualTo("INVALID_CREDENTIALS");
        assertThat(wrongBody.get("detail").asText()).isEqualTo("E-mail ou senha incorretos.");

        MvcResult unknownEmail = loginRaw(uniqueEmail("fantasma"), DEFAULT_PASSWORD, uniqueIp());
        assertThat(unknownEmail.getResponse().getStatus()).isEqualTo(401);
        JsonNode unknownBody = body(unknownEmail);
        assertThat(unknownBody.get("code").asText()).isEqualTo("INVALID_CREDENTIALS");
        assertThat(unknownBody.get("detail").asText()).isEqualTo("E-mail ou senha incorretos.");

        mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

        mockMvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer token-invalido"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

        mockMvc.perform(
                        post("/api/v1/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("email", "invalido", "password", "x"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void refreshRotacionaTokenEReusoRevogaFamiliaEAudita() throws Exception {
        String email = uniqueEmail("eva");
        JsonNode registered = register("Eva Ltda", "Eva", email);
        String adminToken = registered.get("accessToken").asText();

        JsonNode logged = login(email, DEFAULT_PASSWORD);
        String firstRefresh = logged.get("refreshToken").asText();

        MvcResult refreshed = refreshRaw(firstRefresh);
        assertThat(refreshed.getResponse().getStatus()).isEqualTo(200);
        JsonNode rotated = body(refreshed);
        String secondRefresh = rotated.get("refreshToken").asText();
        assertThat(secondRefresh).isNotBlank().isNotEqualTo(firstRefresh);
        assertThat(rotated.get("accessToken").asText()).isNotBlank();
        assertThat(rotated.get("expiresIn").asLong()).isEqualTo(900);

        MvcResult reuse = refreshRaw(firstRefresh);
        assertThat(reuse.getResponse().getStatus()).isEqualTo(401);
        assertThat(body(reuse).get("code").asText()).isEqualTo("UNAUTHENTICATED");

        MvcResult afterReuse = refreshRaw(secondRefresh);
        assertThat(afterReuse.getResponse().getStatus()).isEqualTo(401);

        mockMvc.perform(
                        get("/api/v1/audit-logs")
                                .param("action", "REFRESH_TOKEN_REUSE_DETECTED")
                                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(
                        jsonPath("$.content[0].actorId")
                                .value(logged.get("user").get("id").asText()))
                .andExpect(jsonPath("$.content[0].entityType").value("Session"))
                .andExpect(jsonPath("$.content[0].summary", containsString("Reuso")));

        mockMvc.perform(
                        get("/api/v1/audit-logs")
                                .param("action", "TOKEN_REFRESHED")
                                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));

        MvcResult invalid = refreshRaw("token-que-nao-existe");
        assertThat(invalid.getResponse().getStatus()).isEqualTo(401);
        assertThat(body(invalid).get("code").asText()).isEqualTo("UNAUTHENTICATED");
    }

    @Test
    void logoutRevogaFamiliaDoProprioUsuarioEIdempotente() throws Exception {
        JsonNode userOne = register("Logout Um", "Um", uniqueEmail("um"));
        JsonNode userTwo = register("Logout Dois", "Dois", uniqueEmail("dois"));
        String userOneToken = userOne.get("accessToken").asText();
        String userTwoRefresh = userTwo.get("refreshToken").asText();

        // Token de outro usuário não é revogado pelo ator atual (resposta idempotente).
        mockMvc.perform(
                        post("/api/v1/auth/logout")
                                .header("Authorization", bearer(userOneToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("refreshToken", userTwoRefresh))))
                .andExpect(status().isNoContent());
        assertThat(refreshRaw(userTwoRefresh).getResponse().getStatus()).isEqualTo(200);

        String userOneRefresh = userOne.get("refreshToken").asText();
        mockMvc.perform(
                        post("/api/v1/auth/logout")
                                .header("Authorization", bearer(userOneToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("refreshToken", userOneRefresh))))
                .andExpect(status().isNoContent());
        mockMvc.perform(
                        post("/api/v1/auth/logout")
                                .header("Authorization", bearer(userOneToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("refreshToken", userOneRefresh))))
                .andExpect(status().isNoContent());

        assertThat(refreshRaw(userOneRefresh).getResponse().getStatus()).isEqualTo(401);

        mockMvc.perform(
                        get("/api/v1/audit-logs")
                                .param("action", "USER_LOGGED_OUT")
                                .header("Authorization", bearer(userOneToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void switchOrganizationExigeMembershipAtivaERevogaSessaoAnterior() throws Exception {
        String adminAEmail = uniqueEmail("switch-a");
        String adminBEmail = uniqueEmail("switch-b");
        JsonNode adminA = register("Switch Alfa " + uniqueSuffix(), "Admin Alfa", adminAEmail);
        JsonNode adminB = register("Switch Beta " + uniqueSuffix(), "Admin Beta", adminBEmail);
        String orgAId = adminA.get("activeOrganization").get("id").asText();
        String orgBId = adminB.get("activeOrganization").get("id").asText();

        JsonNode invitation =
                createInvitation(adminB.get("accessToken").asText(), adminAEmail, "AGENT", null);
        MvcResult accepted = acceptInvitationRaw(invitation.get("token").asText(), null, null);
        assertThat(accepted.getResponse().getStatus()).isEqualTo(200);
        JsonNode acceptedBody = body(accepted);
        assertThat(acceptedBody.get("organizationId").asText()).isEqualTo(orgBId);
        assertThat(acceptedBody.get("role").asText()).isEqualTo("AGENT");
        assertThat(acceptedBody.get("email").asText()).isEqualTo(adminAEmail);

        JsonNode logged = login(adminAEmail, DEFAULT_PASSWORD);
        assertThat(logged.get("organizations")).hasSize(2);
        assertThat(logged.get("activeOrganization").get("id").asText()).isEqualTo(orgAId);
        String oldRefresh = logged.get("refreshToken").asText();
        String oldAccess = logged.get("accessToken").asText();

        MvcResult switched =
                mockMvc.perform(
                                post("/api/v1/auth/switch-organization")
                                        .header("Authorization", bearer(oldAccess))
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(toJson(Map.of("organizationId", orgBId))))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.activeOrganization.id").value(orgBId))
                        .andExpect(jsonPath("$.activeOrganization.role").value("AGENT"))
                        .andExpect(jsonPath("$.organizations", hasSize(2)))
                        .andReturn();
        JsonNode switchedBody = body(switched);
        String newAccess = switchedBody.get("accessToken").asText();
        String newRefresh = switchedBody.get("refreshToken").asText();
        assertThat(newRefresh).isNotEqualTo(oldRefresh);
        JsonNode newClaims = jwtPayload(newAccess);
        assertThat(newClaims.get("org").asText()).isEqualTo(orgBId);
        assertThat(newClaims.get("role").asText()).isEqualTo("AGENT");

        assertThat(refreshRaw(oldRefresh).getResponse().getStatus()).isEqualTo(401);
        MvcResult refreshed = refreshRaw(newRefresh);
        assertThat(refreshed.getResponse().getStatus()).isEqualTo(200);
        JsonNode refreshedClaims = jwtPayload(body(refreshed).get("accessToken").asText());
        assertThat(refreshedClaims.get("org").asText()).isEqualTo(orgBId);
        assertThat(refreshedClaims.get("role").asText()).isEqualTo("AGENT");

        mockMvc.perform(
                        post("/api/v1/auth/switch-organization")
                                .header("Authorization", bearer(newAccess))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        toJson(
                                                Map.of(
                                                        "organizationId",
                                                        UUID.randomUUID().toString()))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        String adminBToken = adminB.get("accessToken").asText();
        mockMvc.perform(get("/api/v1/auth/me").header("Authorization", bearer(newAccess)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeOrganization.id").value(orgBId))
                .andExpect(jsonPath("$.activeOrganization.role").value("AGENT"))
                .andExpect(jsonPath("$.organizations", hasSize(2)));

        MvcResult audit =
                mockMvc.perform(
                                get("/api/v1/audit-logs")
                                        .param("action", "ORGANIZATION_SWITCHED")
                                        .header("Authorization", bearer(adminBToken)))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.totalElements").value(1))
                        .andExpect(jsonPath("$.content[0].actorEmail").value(adminAEmail))
                        .andReturn();
        long auditId = body(audit).get("content").get(0).get("id").asLong();
        mockMvc.perform(
                        get("/api/v1/audit-logs/{id}", auditId)
                                .header("Authorization", bearer(adminBToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.beforeState.organizationId").value(orgAId))
                .andExpect(jsonPath("$.afterState.organizationId").value(orgBId));
    }

    @Test
    void rateLimitPorEmailBloqueiaApos5FalhasESucessoZeraContador() throws Exception {
        String email = uniqueEmail("lock");
        String ip = uniqueIp();
        MvcResult registered = registerRaw("Lock Ltda", null, "Lock", email, DEFAULT_PASSWORD);
        assertThat(registered.getResponse().getStatus()).isEqualTo(201);
        String adminToken = body(registered).get("accessToken").asText();

        for (int attempt = 1; attempt <= 4; attempt++) {
            assertThat(loginRaw(email, "SenhaErrada!1", ip).getResponse().getStatus())
                    .isEqualTo(401);
        }
        assertThat(loginRaw(email, DEFAULT_PASSWORD, ip).getResponse().getStatus()).isEqualTo(200);

        for (int attempt = 1; attempt <= 5; attempt++) {
            assertThat(loginRaw(email, "SenhaErrada!1", ip).getResponse().getStatus())
                    .isEqualTo(401);
        }

        MvcResult locked = loginRaw(email, DEFAULT_PASSWORD, ip);
        assertThat(locked.getResponse().getStatus()).isEqualTo(423);
        JsonNode lockedBody = body(locked);
        assertThat(lockedBody.get("code").asText()).isEqualTo("ACCOUNT_LOCKED");
        assertThat(lockedBody.get("detail").asText()).contains("minuto");

        // Bloqueio é por e-mail: outro IP também recebe 423.
        assertThat(loginRaw(email, DEFAULT_PASSWORD, uniqueIp()).getResponse().getStatus())
                .isEqualTo(423);

        // Outro usuário a partir do mesmo IP continua conseguindo entrar (limite de IP é 20).
        String otherEmail = uniqueEmail("outro");
        register("Outro Lock Ltda", "Outro", otherEmail);
        assertThat(loginRaw(otherEmail, DEFAULT_PASSWORD, ip).getResponse().getStatus())
                .isEqualTo(200);

        Integer failures =
                jdbcTemplate.queryForObject(
                        "select count(*) from audit_logs where action = 'LOGIN_FAILED' and"
                                + " actor_email = ?",
                        Integer.class,
                        email);
        assertThat(failures).isEqualTo(9);
        Integer lockedEvents =
                jdbcTemplate.queryForObject(
                        "select count(*) from audit_logs where action = 'ACCOUNT_LOCKED' and"
                                + " actor_email = ?",
                        Integer.class,
                        email);
        assertThat(lockedEvents).isEqualTo(1);

        // O registro de login bem-sucedido é auditado na organização do usuário.
        mockMvc.perform(
                        get("/api/v1/audit-logs")
                                .param("action", "USER_LOGGED_IN")
                                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void rateLimitPorIpBloqueiaApos20Falhas() throws Exception {
        String ip = uniqueIp();
        for (int attempt = 1; attempt <= 20; attempt++) {
            MvcResult result = loginRaw(uniqueEmail("ghost"), "Qualquer!2026", ip);
            assertThat(result.getResponse().getStatus()).isEqualTo(401);
        }
        MvcResult blocked = loginRaw(uniqueEmail("ghost"), "Qualquer!2026", ip);
        assertThat(blocked.getResponse().getStatus()).isEqualTo(429);
        JsonNode blockedBody = body(blocked);
        assertThat(blockedBody.get("code").asText()).isEqualTo("TOO_MANY_REQUESTS");
        assertThat(blockedBody.get("detail").asText()).contains("minuto");

        Integer ipLockedEvents =
                jdbcTemplate.queryForObject(
                        "select count(*) from audit_logs where action = 'ACCOUNT_LOCKED' and"
                                + " entity_type = 'ClientIp' and entity_id = ?",
                        Integer.class,
                        ip);
        assertThat(ipLockedEvents).isEqualTo(1);
    }

    private String slugOf(JsonNode auth) throws Exception {
        MvcResult result =
                mockMvc.perform(
                                get("/api/v1/organization")
                                        .header(
                                                "Authorization",
                                                bearer(auth.get("accessToken").asText())))
                        .andExpect(status().isOk())
                        .andReturn();
        return body(result).get("slug").asText();
    }

    private static JsonNode jwtPayload(String token) throws Exception {
        String[] parts = token.split("\\.");
        assertThat(parts).hasSize(3);
        byte[] decoded = Base64.getUrlDecoder().decode(parts[1]);
        return new ObjectMapper().readTree(decoded);
    }
}
