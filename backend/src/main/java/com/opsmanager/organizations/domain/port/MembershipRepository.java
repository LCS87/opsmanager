package com.opsmanager.organizations.domain.port;

import com.opsmanager.organizations.domain.model.Membership;
import com.opsmanager.shared.domain.security.Role;
import java.util.Optional;
import java.util.UUID;

/** Porta de persistência de memberships (sempre com filtro explícito de organização). */
public interface MembershipRepository {

    Optional<Membership> findById(UUID organizationId, UUID membershipId);

    Optional<Membership> findByOrganizationAndUser(UUID organizationId, UUID userId);

    long countActiveByOrganizationAndRole(UUID organizationId, Role role);

    long countActiveByOrganizationAndDepartment(UUID organizationId, UUID departmentId);

    Membership save(Membership membership);
}
