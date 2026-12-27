package com.opsmanager.audit.application.port.in;

import com.opsmanager.audit.application.query.AuditLogDetailView;
import com.opsmanager.audit.application.query.AuditLogSummaryView;
import com.opsmanager.audit.application.query.SearchAuditLogsQuery;
import com.opsmanager.shared.application.PagedResult;
import com.opsmanager.shared.application.security.Actor;

/** Casos de uso de consulta da trilha de auditoria (restritos à organização do ator). */
public interface AuditQueryUseCase {

    PagedResult<AuditLogSummaryView> search(Actor actor, SearchAuditLogsQuery query);

    AuditLogDetailView get(Actor actor, long id);
}
