package com.opsmanager.auth.domain.model;

import com.opsmanager.shared.domain.security.Role;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Dados associados a um refresh token opaco armazenado no Redis (chave = hash SHA-256). */
public record RefreshTokenData(
        UUID userId, UUID organizationId, Role role, UUID familyId, Instant issuedAt) {

    public RefreshTokenData {
        Objects.requireNonNull(userId, "userId must not be null");
        Objects.requireNonNull(organizationId, "organizationId must not be null");
        Objects.requireNonNull(role, "role must not be null");
        Objects.requireNonNull(familyId, "familyId must not be null");
        Objects.requireNonNull(issuedAt, "issuedAt must not be null");
    }
}
