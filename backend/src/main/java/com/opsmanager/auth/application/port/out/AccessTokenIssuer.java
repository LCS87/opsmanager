package com.opsmanager.auth.application.port.out;

import com.opsmanager.shared.domain.security.Role;
import java.time.Duration;
import java.util.UUID;

/** Porta de emissão do access token JWT (HS256, 15 min) e da validade do refresh token. */
public interface AccessTokenIssuer {

    IssuedAccessToken issue(UserAccount user, UUID organizationId, Role role);

    Duration refreshTokenTtl();
}
