package com.opsmanager.audit.application.query;

import java.time.Instant;
import java.util.UUID;

/** Item da listagem paginada de auditoria. */
public record AuditLogSummaryView(
        Long id,
        UUID actorId,
        String actorEmail,
        String action,
        String entityType,
        String entityId,
        String summary,
        Instant occurredAt) {}
