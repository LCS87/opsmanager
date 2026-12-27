package com.opsmanager.audit.application.event;

import com.opsmanager.shared.application.port.AuditEvent;
import java.util.Objects;

/** Evento interno (Spring) com o contexto da requisição já enriquecido para persistência. */
public record AuditRecordRequested(
        AuditEvent event, String ipAddress, String userAgent, String correlationId) {

    public AuditRecordRequested {
        Objects.requireNonNull(event, "event must not be null");
    }
}
