package com.opsmanager.audit.domain.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Critérios de busca de auditoria, sempre limitados a uma organização. */
public record AuditSearchCriteria(
        UUID organizationId,
        UUID actorId,
        String action,
        String entityType,
        String entityId,
        Instant from,
        Instant to,
        int page,
        int size) {

    public AuditSearchCriteria {
        Objects.requireNonNull(organizationId, "organizationId must not be null");
        if (page < 0) {
            throw new IllegalArgumentException("page deve ser >= 0");
        }
        if (size < 1 || size > 100) {
            throw new IllegalArgumentException("size deve estar entre 1 e 100");
        }
        action = blankToNull(action);
        entityType = blankToNull(entityType);
        entityId = blankToNull(entityId);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
