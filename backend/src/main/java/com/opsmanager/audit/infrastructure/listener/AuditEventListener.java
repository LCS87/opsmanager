package com.opsmanager.audit.infrastructure.listener;

import com.opsmanager.audit.application.event.AuditRecordRequested;
import com.opsmanager.audit.application.port.out.AuditLogRepository;
import com.opsmanager.audit.domain.model.AuditLog;
import com.opsmanager.shared.application.port.AuditEvent;
import java.time.Clock;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Persiste os eventos de auditoria no {@code BEFORE_COMMIT} da transação: se o caso de uso sofrer
 * rollback, o registro também é descartado. Eventos de falha usam transação própria (REQUIRES_NEW)
 * via {@code publishIndependently}.
 */
@Component
public class AuditEventListener {

    private final AuditLogRepository auditLogRepository;
    private final Clock clock;

    public AuditEventListener(AuditLogRepository auditLogRepository, Clock clock) {
        this.auditLogRepository = auditLogRepository;
        this.clock = clock;
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void onAuditRecordRequested(AuditRecordRequested request) {
        AuditEvent event = request.event();
        auditLogRepository.save(
                AuditLog.record(
                        event.organizationId(),
                        event.actorId(),
                        event.actorEmail(),
                        event.action(),
                        event.entityType(),
                        event.entityId(),
                        event.summary(),
                        event.beforeState(),
                        event.afterState(),
                        request.ipAddress(),
                        request.userAgent(),
                        request.correlationId(),
                        clock.instant()));
    }
}
