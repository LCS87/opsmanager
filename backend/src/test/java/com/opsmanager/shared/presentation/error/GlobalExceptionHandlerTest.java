package com.opsmanager.shared.presentation.error;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.opsmanager.shared.application.exception.AccountLockedException;
import com.opsmanager.shared.application.exception.BusinessRuleException;
import com.opsmanager.shared.application.exception.ConflictException;
import com.opsmanager.shared.application.exception.InvalidCredentialsException;
import com.opsmanager.shared.application.exception.ResourceNotFoundException;
import com.opsmanager.shared.application.exception.ServiceUnavailableException;
import com.opsmanager.shared.application.exception.TooManyRequestsException;
import com.opsmanager.shared.application.exception.UnauthenticatedException;
import com.opsmanager.shared.application.exception.UnprocessableEntityException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Garante o contrato de erros RFC 9457 do handler global (400, 403, 404, 405, 409 e 500). */
@WebMvcTest(GlobalExceptionHandlerTest.TestController.class)
@Import(GlobalExceptionHandlerTest.TestController.class)
@AutoConfigureMockMvc(addFilters = false)
class GlobalExceptionHandlerTest {

    private static final String UUID_PATTERN =
            "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}";

    @Autowired private MockMvc mockMvc;

    @Test
    void requisicaoValidaRetorna201() throws Exception {
        mockMvc.perform(
                        post("/test/things")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"name\":\"Compressor\",\"email\":\"ana@empresa.com\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Compressor"));
    }

    @Test
    void corpoInvalidoRetorna400ComListaDeCamposOrdenada() throws Exception {
        mockMvc.perform(
                        post("/test/things")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"name\":\"\",\"email\":\"invalido\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value("Erro de validação"))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(
                        jsonPath("$.type")
                                .value("https://opsmanager.dev/problems/validation-error"))
                .andExpect(jsonPath("$.instance").value("/test/things"))
                .andExpect(jsonPath("$.traceId", matchesPattern(UUID_PATTERN)))
                .andExpect(jsonPath("$.errors", hasSize(2)))
                .andExpect(jsonPath("$.errors[0].field").value("email"))
                .andExpect(jsonPath("$.errors[1].field").value("name"));
    }

    @Test
    void parametroForaDaFaixaRetorna400ComCampo() throws Exception {
        mockMvc.perform(get("/test/constrained").param("size", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors", hasSize(1)))
                .andExpect(jsonPath("$.errors[0].field").value("size"));
    }

    @Test
    void recursoInexistenteRetorna404() throws Exception {
        mockMvc.perform(get("/test/not-found"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"))
                .andExpect(jsonPath("$.detail").value("Ativo não encontrado: 123"));
    }

    @Test
    void regraDeNegocioVioladaRetorna400() throws Exception {
        mockMvc.perform(get("/test/business-rule"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BUSINESS_RULE_VIOLATION"))
                .andExpect(
                        jsonPath("$.detail")
                                .value("Ativo com ordens em andamento não pode ser baixado."));
    }

    @Test
    void conflitoDeDadosRetorna409() throws Exception {
        mockMvc.perform(get("/test/conflict"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"))
                .andExpect(jsonPath("$.detail").value("Já existe um ativo com o código EQ-0001."));
    }

    @Test
    void acessoNegadoRetorna403() throws Exception {
        mockMvc.perform(get("/test/forbidden"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"))
                .andExpect(
                        jsonPath("$.detail")
                                .value("Você não tem permissão para realizar esta operação."));
    }

    @Test
    void credenciaisInvalidasRetornam401() throws Exception {
        mockMvc.perform(get("/test/invalid-credentials"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
                .andExpect(jsonPath("$.detail").value("E-mail ou senha incorretos."));
    }

    @Test
    void naoAutenticadoRetorna401() throws Exception {
        mockMvc.perform(get("/test/unauthenticated"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.detail").value("Autenticação necessária."));
    }

    @Test
    void entidadeNaoProcessavelRetorna422() throws Exception {
        mockMvc.perform(get("/test/unprocessable"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("UNPROCESSABLE_ENTITY"))
                .andExpect(jsonPath("$.detail").value("Departamento inativo."));
    }

    @Test
    void contaBloqueadaRetorna423() throws Exception {
        mockMvc.perform(get("/test/account-locked"))
                .andExpect(status().isLocked())
                .andExpect(jsonPath("$.code").value("ACCOUNT_LOCKED"))
                .andExpect(
                        jsonPath("$.detail")
                                .value(
                                        "Muitas tentativas de login. Tente novamente em 15"
                                                + " minutos."));
    }

    @Test
    void muitasRequisicoesRetornam429() throws Exception {
        mockMvc.perform(get("/test/too-many-requests"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("TOO_MANY_REQUESTS"))
                .andExpect(
                        jsonPath("$.detail")
                                .value(
                                        "Muitas tentativas de login a partir deste endereço. Tente"
                                                + " novamente em 5 minutos."));
    }

    @Test
    void dependenciaIndisponivelRetorna503() throws Exception {
        mockMvc.perform(get("/test/service-unavailable"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("SERVICE_UNAVAILABLE"))
                .andExpect(
                        jsonPath("$.detail")
                                .value(
                                        "Serviço de autenticação indisponível. Tente novamente em"
                                                + " instantes."));
    }

    @Test
    void erroInesperadoRetorna500SemVazarDetalhesInternos() throws Exception {
        mockMvc.perform(get("/test/unexpected"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(
                        jsonPath("$.detail")
                                .value("Erro interno inesperado. Tente novamente mais tarde."))
                .andExpect(jsonPath("$.detail", not(containsString("secreto"))))
                .andExpect(jsonPath("$.traceId", matchesPattern(UUID_PATTERN)));
    }

    @Test
    void jsonMalformadoRetorna400() throws Exception {
        mockMvc.perform(
                        post("/test/things")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"name\": \"sem fechar"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST_BODY"));
    }

    @Test
    void metodoNaoSuportadoRetorna405() throws Exception {
        mockMvc.perform(delete("/test/things"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
    }

    @RestController
    @Validated
    static class TestController {

        @PostMapping("/test/things")
        ResponseEntity<Map<String, Object>> create(@Valid @RequestBody CreateThingRequest body) {
            return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("name", body.name()));
        }

        @GetMapping("/test/constrained")
        String constrained(
                @RequestParam @Min(value = 1, message = "deve ser maior ou igual a 1") int size) {
            return "ok:" + size;
        }

        @GetMapping("/test/not-found")
        void notFound() {
            throw new ResourceNotFoundException("Ativo não encontrado: 123");
        }

        @GetMapping("/test/business-rule")
        void businessRule() {
            throw new BusinessRuleException("Ativo com ordens em andamento não pode ser baixado.");
        }

        @GetMapping("/test/conflict")
        void conflict() {
            throw new ConflictException("Já existe um ativo com o código EQ-0001.");
        }

        @GetMapping("/test/forbidden")
        void forbidden() {
            throw new AccessDeniedException("negado");
        }

        @GetMapping("/test/invalid-credentials")
        void invalidCredentials() {
            throw new InvalidCredentialsException("E-mail ou senha incorretos.");
        }

        @GetMapping("/test/unauthenticated")
        void unauthenticated() {
            throw new UnauthenticatedException("Autenticação necessária.");
        }

        @GetMapping("/test/unprocessable")
        void unprocessable() {
            throw new UnprocessableEntityException("Departamento inativo.");
        }

        @GetMapping("/test/account-locked")
        void accountLocked() {
            throw new AccountLockedException(
                    "Muitas tentativas de login. Tente novamente em 15 minutos.");
        }

        @GetMapping("/test/too-many-requests")
        void tooManyRequests() {
            throw new TooManyRequestsException(
                    "Muitas tentativas de login a partir deste endereço. Tente novamente em 5"
                            + " minutos.");
        }

        @GetMapping("/test/service-unavailable")
        void serviceUnavailable() {
            throw new ServiceUnavailableException(
                    "Serviço de autenticação indisponível. Tente novamente em instantes.");
        }

        @GetMapping("/test/unexpected")
        void unexpected() {
            throw new IllegalStateException("detalhe interno secreto");
        }
    }

    record CreateThingRequest(
            @NotBlank(message = "não deve estar em branco") String name,
            @Email(message = "deve ser um e-mail válido")
                    @NotBlank(message = "não deve estar em branco")
                    String email) {}
}
