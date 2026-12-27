package com.opsmanager.organizations.application.query;

import java.time.Instant;
import java.util.UUID;

/** Convite da organização (sem o token/hash). */
public record InvitationView(
        UUID id,
        String email,
        String role,
        UUID departmentId,
        String departmentName,
        String status,
        UUID invitedBy,
        Instant expiresAt,
        Instant acceptedAt,
        Instant revokedAt,
        Instant createdAt) {}
