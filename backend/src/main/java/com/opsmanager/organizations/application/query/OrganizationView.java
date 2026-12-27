package com.opsmanager.organizations.application.query;

import java.time.Instant;
import java.util.UUID;

/** Dados públicos da organização ativa. */
public record OrganizationView(
        UUID id,
        String name,
        String slug,
        String document,
        String timezone,
        String status,
        Instant createdAt,
        Instant updatedAt) {}
