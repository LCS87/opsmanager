package com.opsmanager.shared.application.exception;

/** Dependência de estado (ex.: Redis) indisponível. Traduzido para HTTP 503. */
public class ServiceUnavailableException extends RuntimeException {

    public ServiceUnavailableException(String message) {
        super(message);
    }

    public ServiceUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
