package com.opsmanager.auth.application.port.out;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Porta de saída do auth para identidades globais (implementada em {@code users.infrastructure}).
 */
public interface UserAccountPort {

    Optional<UserAccount> findByEmail(String email);

    Optional<UserAccount> findById(UUID userId);

    boolean existsByEmail(String email);

    UserAccount createUser(String name, String email, String passwordHash);

    void recordLogin(UUID userId, Instant at);
}
