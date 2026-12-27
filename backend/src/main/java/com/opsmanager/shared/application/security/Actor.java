package com.opsmanager.shared.application.security;

import com.opsmanager.shared.domain.security.Role;
import java.util.Objects;
import java.util.UUID;

/** Ator autenticado da requisição (usuário + organização ativa + papel). */
public record Actor(UUID userId, UUID organizationId, Role role, String name, String email) {

    public Actor {
        Objects.requireNonNull(userId, "userId must not be null");
        Objects.requireNonNull(organizationId, "organizationId must not be null");
        Objects.requireNonNull(role, "role must not be null");
        Objects.requireNonNull(name, "name must not be null");
        Objects.requireNonNull(email, "email must not be null");
    }
}
