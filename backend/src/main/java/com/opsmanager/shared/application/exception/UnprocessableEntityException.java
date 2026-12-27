package com.opsmanager.shared.application.exception;

/**
 * Requisição sintaticamente válida, porém semanticamente inaceitável (ex.: referência a
 * departamento inativo). Traduzida para HTTP 422.
 */
public class UnprocessableEntityException extends RuntimeException {

    public UnprocessableEntityException(String message) {
        super(message);
    }
}
