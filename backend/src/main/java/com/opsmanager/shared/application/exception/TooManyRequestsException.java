package com.opsmanager.shared.application.exception;

/** Limite de requisições excedido (ex.: tentativas de login por IP). Traduzido para 429. */
public class TooManyRequestsException extends RuntimeException {

    public TooManyRequestsException(String message) {
        super(message);
    }
}
