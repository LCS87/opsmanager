package com.opsmanager.organizations.application.port.out;

import java.util.Optional;
import java.util.UUID;

/**
 * Porta de saída do módulo organizations para identidades globais (implementada em {@code
 * users.infrastructure}). Usada na criação de usuário no aceite de convite e em consultas.
 */
public interface UserDirectory {

    Optional<UserInfo> findByEmail(String email);

    Optional<UserInfo> findById(UUID id);

    UserInfo createUser(String name, String email, String passwordHash);
}
