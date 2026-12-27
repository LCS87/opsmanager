package com.opsmanager.audit.application.query;

import com.opsmanager.shared.application.exception.BusinessRuleException;
import java.time.Instant;
import java.util.UUID;

/** Filtros e paginação da consulta de auditoria. */
public record SearchAuditLogsQuery(
        UUID actorId,
        String action,
        String entityType,
        String entityId,
        Instant from,
        Instant to,
        int page,
        int size) {

    public SearchAuditLogsQuery {
        if (page < 0) {
            throw new BusinessRuleException("O parâmetro page deve ser maior ou igual a 0.");
        }
        if (size < 1 || size > 100) {
            throw new BusinessRuleException("O parâmetro size deve estar entre 1 e 100.");
        }
    }
}
