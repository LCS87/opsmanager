package com.opsmanager.shared.application.exception;

/** Violação de regra de negócio. O handler global traduz para HTTP 400. */
public class BusinessRuleException extends RuntimeException {

    public BusinessRuleException(String message) {
        super(message);
    }
}
