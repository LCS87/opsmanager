package com.opsmanager.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Suporte aos testes de integração da API: helpers para registrar organizações, autenticar, criar
 * convites e aceitar convites via HTTP real (MockMvc + filtros de segurança), com e-mails e IPs
 * únicos por chamada para evitar colisões entre testes que compartilham os containers.
 */
public abstract class AbstractApiIntegrationTest extends AbstractIntegrationTest {

    protected static final String DEFAULT_PASSWORD = "SenhaForte!2026";
    protected static final String VALID_CNPJ = "11222333000181";
    protected static final String VALID_CPF = "52998224725";

    @Autowired protected MockMvc mockMvc;
    @Autowired protected ObjectMapper objectMapper;

    protected static String uniqueEmail(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
    }

    protected static String uniqueSuffix() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    protected static String uniqueIp() {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        return "10."
                + random.nextInt(1, 250)
                + "."
                + random.nextInt(1, 250)
                + "."
                + random.nextInt(1, 250);
    }

    protected String toJson(Object value) throws Exception {
        return objectMapper.writeValueAsString(value);
    }

    protected JsonNode body(MvcResult result) throws Exception {
        return objectMapper.readTree(
                result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    protected String bearer(String accessToken) {
        return "Bearer " + accessToken;
    }

    protected MvcResult registerRaw(
            String organizationName,
            String document,
            String adminName,
            String adminEmail,
            String password)
            throws Exception {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("organizationName", organizationName);
        if (document != null) {
            payload.put("document", document);
        }
        payload.put("adminName", adminName);
        payload.put("adminEmail", adminEmail);
        payload.put("password", password);
        return mockMvc.perform(
                        post("/api/v1/auth/register")
                                .header("X-Forwarded-For", uniqueIp())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(payload)))
                .andReturn();
    }

    protected JsonNode register(String organizationName, String adminName, String email)
            throws Exception {
        MvcResult result = registerRaw(organizationName, null, adminName, email, DEFAULT_PASSWORD);
        if (result.getResponse().getStatus() != 201) {
            throw new AssertionError(
                    "Registro falhou: "
                            + result.getResponse().getStatus()
                            + " "
                            + result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        }
        return body(result);
    }

    protected MvcResult loginRaw(String email, String password, String clientIp) throws Exception {
        return mockMvc.perform(
                        post("/api/v1/auth/login")
                                .header("X-Forwarded-For", clientIp)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("email", email, "password", password))))
                .andReturn();
    }

    protected JsonNode login(String email, String password) throws Exception {
        MvcResult result = loginRaw(email, password, uniqueIp());
        if (result.getResponse().getStatus() != 200) {
            throw new AssertionError(
                    "Login falhou: "
                            + result.getResponse().getStatus()
                            + " "
                            + result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        }
        return body(result);
    }

    protected MvcResult refreshRaw(String refreshToken) throws Exception {
        return mockMvc.perform(
                        post("/api/v1/auth/refresh")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(Map.of("refreshToken", refreshToken))))
                .andReturn();
    }

    protected MvcResult createInvitationRaw(
            String adminAccessToken, String email, String role, String departmentId)
            throws Exception {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("email", email);
        payload.put("role", role);
        if (departmentId != null) {
            payload.put("departmentId", departmentId);
        }
        return mockMvc.perform(
                        post("/api/v1/invitations")
                                .header("Authorization", bearer(adminAccessToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(payload)))
                .andReturn();
    }

    protected JsonNode createInvitation(
            String adminAccessToken, String email, String role, String departmentId)
            throws Exception {
        MvcResult result = createInvitationRaw(adminAccessToken, email, role, departmentId);
        if (result.getResponse().getStatus() != 201) {
            throw new AssertionError(
                    "Criação de convite falhou: "
                            + result.getResponse().getStatus()
                            + " "
                            + result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        }
        return body(result);
    }

    protected MvcResult acceptInvitationRaw(String token, String name, String password)
            throws Exception {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("name", name);
        payload.put("password", password);
        return mockMvc.perform(
                        post("/api/v1/invitations/{token}/accept", token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(toJson(payload)))
                .andReturn();
    }

    /**
     * Convida um novo usuário, aceita o convite criando a conta e devolve o resultado do login (com
     * tokens e dados da organização ativa).
     */
    protected JsonNode inviteAndLogin(
            String adminAccessToken, String email, String role, String departmentId, String name)
            throws Exception {
        JsonNode invitation = createInvitation(adminAccessToken, email, role, departmentId);
        MvcResult accepted =
                acceptInvitationRaw(invitation.get("token").asText(), name, DEFAULT_PASSWORD);
        if (accepted.getResponse().getStatus() != 200) {
            throw new AssertionError(
                    "Aceite de convite falhou: "
                            + accepted.getResponse().getStatus()
                            + " "
                            + accepted.getResponse().getContentAsString(StandardCharsets.UTF_8));
        }
        return login(email, DEFAULT_PASSWORD);
    }

    /** Cria um departamento como administrador e devolve o id criado. */
    protected String createDepartment(String adminAccessToken, String name) throws Exception {
        MvcResult result =
                mockMvc.perform(
                                post("/api/v1/departments")
                                        .header("Authorization", bearer(adminAccessToken))
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(toJson(Map.of("name", name))))
                        .andExpect(status().isCreated())
                        .andReturn();
        return body(result).get("id").asText();
    }
}
