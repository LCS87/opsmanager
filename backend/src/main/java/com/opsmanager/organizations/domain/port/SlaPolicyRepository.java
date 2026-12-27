package com.opsmanager.organizations.domain.port;

import com.opsmanager.organizations.domain.model.SlaPolicy;
import com.opsmanager.shared.domain.model.Priority;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Porta de persistência das políticas de SLA. */
public interface SlaPolicyRepository {

    List<SlaPolicy> findByOrganization(UUID organizationId);

    Optional<SlaPolicy> findByOrganizationAndPriority(UUID organizationId, Priority priority);

    List<SlaPolicy> saveAll(List<SlaPolicy> policies);

    SlaPolicy save(SlaPolicy policy);
}
