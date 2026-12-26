package com.opsmanager.shared.application.exception;

/**
 * Recurso inexistente ou inacessível ao tenant/ator atual. O handler global traduz para HTTP 404
 * (inclusive para recursos de outra organização, evitando enumeração de identificadores).
 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
