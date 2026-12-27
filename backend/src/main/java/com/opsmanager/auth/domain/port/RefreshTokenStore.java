package com.opsmanager.auth.domain.port;

import com.opsmanager.auth.domain.model.RefreshTokenData;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

/**
 * Porta de armazenamento de refresh tokens (Redis). Tokens ativos ficam em {@code
 * auth:refresh:{hash}}; ao rotacionar, o token usado vira um marcador em {@code
 * auth:rotated:{hash}} para detecção de reuso.
 */
public interface RefreshTokenStore {

    void save(String tokenHash, RefreshTokenData data, Duration ttl);

    Optional<RefreshTokenData> findActive(String tokenHash);

    /** Marca o token como rotacionado (remove o ativo e grava o marcador de reuso). */
    void markRotated(String tokenHash, RefreshTokenData data, Duration ttl);

    Optional<RefreshTokenData> findRotated(String tokenHash);

    void revokeFamily(UUID userId, UUID familyId);

    void revokeAllForUser(UUID userId);

    void revokeAllForUserAndOrganization(UUID userId, UUID organizationId);
}
