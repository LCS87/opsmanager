package com.opsmanager.organizations.application.query;

import java.time.Instant;
import java.util.UUID;

/** Convite recém-criado; o token em texto puro é exibido apenas nesta resposta. */
public record InvitationCreatedView(
        UUID id,
        String email,
        String role,
        UUID departmentId,
        String departmentName,
        String status,
        Instant expiresAt,
        Instant createdAt,
        String token) {}
