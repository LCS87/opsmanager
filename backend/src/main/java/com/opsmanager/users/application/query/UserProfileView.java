package com.opsmanager.users.application.query;

import java.time.Instant;
import java.util.UUID;

/** Representação pública do perfil do usuário autenticado. */
public record UserProfileView(
        UUID id,
        String name,
        String email,
        String status,
        Instant lastLoginAt,
        Instant createdAt,
        Instant updatedAt) {}
