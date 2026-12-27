package com.opsmanager.shared.application.exception;

/** Conta temporariamente bloqueada por excesso de tentativas de login. Traduzido para 423. */
public class AccountLockedException extends RuntimeException {

    public AccountLockedException(String message) {
        super(message);
    }
}
