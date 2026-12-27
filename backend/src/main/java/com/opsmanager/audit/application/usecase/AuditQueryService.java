package com.opsmanager.audit.application.usecase;

import com.opsmanager.audit.application.port.in.AuditQueryUseCase;
import com.opsmanager.audit.application.port.out.AuditLogRepository;
import com.opsmanager.audit.application.query.AuditLogDetailView;
import com.opsmanager.audit.application.query.AuditLogSummaryView;
import com.opsmanager.audit.application.query.SearchAuditLogsQuery;
import com.opsmanager.audit.domain.model.AuditLog;
import com.opsmanager.audit.domain.model.AuditSearchCriteria;
import com.opsmanager.shared.application.PagedResult;
import com.opsmanager.shared.application.exception.ResourceNotFoundException;
import com.opsmanager.shared.application.security.Actor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Consulta da auditoria sempre filtrada pela organização do ator autenticado. */
@Service
public class AuditQueryService implements AuditQueryUseCase {

    private final AuditLogRepository auditLogRepository;

    public AuditQueryService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResult<AuditLogSummaryView> search(Actor actor, SearchAuditLogsQuery query) {
        AuditSearchCriteria criteria =
                new AuditSearchCriteria(
                        actor.organizationId(),
                        query.actorId(),
                        query.action(),
                        query.entityType(),
                        query.entityId(),
                        query.from(),
                        query.to(),
                        query.page(),
                        query.size());
        return auditLogRepository.search(criteria).map(AuditQueryService::toSummary);
    }

    @Override
    @Transactional(readOnly = true)
    public AuditLogDetailView get(Actor actor, long id) {
        AuditLog log =
                auditLogRepository
                        .findById(actor.organizationId(), id)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Registro de auditoria não encontrado."));
        return new AuditLogDetailView(
                log.id(),
                log.organizationId(),
                log.actorId(),
                log.actorEmail(),
                log.action(),
                log.entityType(),
                log.entityId(),
                log.summary(),
                log.beforeState(),
                log.afterState(),
                log.ipAddress(),
                log.userAgent(),
                log.correlationId(),
                log.occurredAt());
    }

    private static AuditLogSummaryView toSummary(AuditLog log) {
        return new AuditLogSummaryView(
                log.id(),
                log.actorId(),
                log.actorEmail(),
                log.action(),
                log.entityType(),
                log.entityId(),
                log.summary(),
                log.occurredAt());
    }
}
