package com.opsmanager.auth.infrastructure.security;

import com.opsmanager.shared.domain.security.Role;
import java.util.UUID;

/** Claims validadas de um access token JWT. */
public record JwtClaims(UUID userId, UUID organizationId, Role role, String name, String jti) {}
