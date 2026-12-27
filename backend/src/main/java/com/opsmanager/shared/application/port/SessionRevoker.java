package com.opsmanager.shared.application.port;

import java.util.UUID;

/**
 * Porta para revogar todas as famílias de refresh tokens de um usuário (implementada pelo módulo
 * {@code auth}). Usada em troca de senha, desativação de membro e mudança de papel.
 */
public interface SessionRevoker {

    void revokeAllForUser(UUID userId);
}
