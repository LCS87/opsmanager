package com.opsmanager.shared.application.port;

/** Porta de hash/verificação de senhas (BCrypt custo 12 em produção). */
public interface PasswordHasher {

    String hash(String rawPassword);

    boolean matches(String rawPassword, String passwordHash);
}
