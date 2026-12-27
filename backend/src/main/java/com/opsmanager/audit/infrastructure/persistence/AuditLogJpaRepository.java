package com.opsmanager.audit.infrastructure.persistence;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

/** Spring Data JPA de {@link AuditLogEntity}, com suporte a Specifications para filtros. */
public interface AuditLogJpaRepository
        extends JpaRepository<AuditLogEntity, Long>, JpaSpecificationExecutor<AuditLogEntity> {

    Optional<AuditLogEntity> findByIdAndOrganizationId(Long id, UUID organizationId);
}
