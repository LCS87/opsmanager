package com.opsmanager.audit.application.port.out;

import com.opsmanager.audit.domain.model.AuditLog;
import com.opsmanager.audit.domain.model.AuditSearchCriteria;
import com.opsmanager.shared.application.PagedResult;
import java.util.Optional;
import java.util.UUID;

/** Porta de persistência/consulta de auditoria. */
public interface AuditLogRepository {

    AuditLog save(AuditLog log);

    PagedResult<AuditLog> search(AuditSearchCriteria criteria);

    Optional<AuditLog> findById(UUID organizationId, long id);
}
