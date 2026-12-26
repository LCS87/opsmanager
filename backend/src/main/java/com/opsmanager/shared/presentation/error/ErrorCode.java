package com.opsmanager.shared.presentation.error;

import java.util.Locale;
import org.springframework.http.HttpStatus;

/** Catálogo de erros da API (ver docs/04-api.md, seção 2). */
public enum ErrorCode {
    VALIDATION_ERROR(HttpStatus.BAD_REQUEST, "Erro de validação"),
    INVALID_REQUEST_BODY(HttpStatus.BAD_REQUEST, "Requisição inválida"),
    BUSINESS_RULE_VIOLATION(HttpStatus.BAD_REQUEST, "Regra de negócio violada"),
    INVALID_TRANSITION(HttpStatus.BAD_REQUEST, "Transição inválida"),
    UNAUTHENTICATED(HttpStatus.UNAUTHORIZED, "Não autenticado"),
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "Credenciais inválidas"),
    ACCESS_DENIED(HttpStatus.FORBIDDEN, "Acesso negado"),
    RESOURCE_NOT_FOUND(HttpStatus.NOT_FOUND, "Recurso não encontrado"),
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "Método não permitido"),
    CONFLICT(HttpStatus.CONFLICT, "Conflito de dados"),
    ACCOUNT_LOCKED(HttpStatus.LOCKED, "Conta temporariamente bloqueada"),
    UNPROCESSABLE_ENTITY(HttpStatus.UNPROCESSABLE_ENTITY, "Entidade não processável"),
    TOO_MANY_REQUESTS(HttpStatus.TOO_MANY_REQUESTS, "Muitas requisições"),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "Erro interno"),
    SERVICE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "Serviço indisponível");

    private final HttpStatus status;
    private final String title;

    ErrorCode(HttpStatus status, String title) {
        this.status = status;
        this.title = title;
    }

    public HttpStatus status() {
        return status;
    }

    public String title() {
        return title;
    }

    /**
     * Identificador usado na URI do problema: {@code validation-error}, {@code resource-not-found}…
     */
    public String slug() {
        return name().toLowerCase(Locale.ROOT).replace('_', '-');
    }
}
