package com.opsmanager.audit.application.query;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** Detalhe de um registro de auditoria, com estados before/after e metadados da requisição. */
public record AuditLogDetailView(
        Long id,
        UUID organizationId,
        UUID actorId,
        String actorEmail,
        String action,
        String entityType,
        String entityId,
        String summary,
        Map<String, Object> beforeState,
        Map<String, Object> afterState,
        String ipAddress,
        String userAgent,
        String correlationId,
        Instant occurredAt) {}
