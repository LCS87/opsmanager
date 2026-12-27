package com.opsmanager.shared.application.exception;

/** Credenciais inválidas (mensagem genérica). Traduzido para HTTP 401 INVALID_CREDENTIALS. */
public class InvalidCredentialsException extends RuntimeException {

    public InvalidCredentialsException(String message) {
        super(message);
    }
}
