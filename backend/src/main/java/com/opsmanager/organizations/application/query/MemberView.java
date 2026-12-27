package com.opsmanager.organizations.application.query;

import java.time.Instant;
import java.util.UUID;

/** Membro da organização (membership + dados do usuário + departamento). */
public record MemberView(
        UUID id,
        UUID userId,
        String name,
        String email,
        String role,
        String status,
        UUID departmentId,
        String departmentName,
        Instant createdAt,
        Instant updatedAt) {}
