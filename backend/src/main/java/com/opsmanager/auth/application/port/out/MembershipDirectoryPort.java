package com.opsmanager.auth.application.port.out;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Porta de saída do auth para memberships ativas (implementada em {@code
 * organizations.infrastructure}). As consultas explícitas por usuário/organização funcionam também
 * em sessões root (login, refresh e filtro JWT, onde ainda não há tenant no contexto).
 */
public interface MembershipDirectoryPort {

    /** Memberships ativas do usuário, ordenadas pela criação (mais antiga primeiro). */
    List<MembershipSnapshot> findActiveByUserId(UUID userId);

    Optional<MembershipSnapshot> findActive(UUID userId, UUID organizationId);
}
