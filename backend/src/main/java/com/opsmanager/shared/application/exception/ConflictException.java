package com.opsmanager.shared.application.exception;

/** Conflito com o estado atual dos dados (ex.: unicidade violada). Traduzido para HTTP 409. */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
