package com.opsmanager.organizations.domain.port;

import com.opsmanager.organizations.domain.model.Organization;
import java.util.Optional;
import java.util.UUID;

/** Porta de persistência de organizações (tabela global, sem filtro de tenant). */
public interface OrganizationRepository {

    Optional<Organization> findById(UUID id);

    boolean existsBySlug(String slug);

    Organization save(Organization organization);
}
