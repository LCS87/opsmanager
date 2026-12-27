package com.opsmanager.shared.application.exception;

/** Requisição não autenticada (token inválido, expirado ou revogado). Traduzido para 401. */
public class UnauthenticatedException extends RuntimeException {

    public UnauthenticatedException(String message) {
        super(message);
    }
}
