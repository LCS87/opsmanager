package com.opsmanager.organizations.application.query;

import java.time.Instant;
import java.util.UUID;

/** Política de SLA da organização. */
public record SlaPolicyView(
        String priority,
        int responseMinutes,
        int resolutionMinutes,
        Instant updatedAt,
        UUID updatedBy) {}
