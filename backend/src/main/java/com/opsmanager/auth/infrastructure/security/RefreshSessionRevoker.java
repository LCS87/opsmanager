package com.opsmanager.auth.infrastructure.security;

import com.opsmanager.auth.domain.port.RefreshTokenStore;
import com.opsmanager.shared.application.port.SessionRevoker;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Implementação da porta compartilhada {@link SessionRevoker} sobre o armazenamento de tokens. */
@Component
public class RefreshSessionRevoker implements SessionRevoker {

    private final RefreshTokenStore refreshTokenStore;

    public RefreshSessionRevoker(RefreshTokenStore refreshTokenStore) {
        this.refreshTokenStore = refreshTokenStore;
    }

    @Override
    public void revokeAllForUser(UUID userId) {
        refreshTokenStore.revokeAllForUser(userId);
    }
}
