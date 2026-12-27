package com.opsmanager.organizations.infrastructure.persistence;

import com.opsmanager.organizations.domain.model.MembershipStatus;
import com.opsmanager.shared.domain.security.Role;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MembershipJpaRepository extends JpaRepository<MembershipEntity, UUID> {

    Optional<MembershipEntity> findByIdAndOrganizationId(UUID id, UUID organizationId);

    Optional<MembershipEntity> findByOrganizationIdAndUserId(UUID organizationId, UUID userId);

    long countByOrganizationIdAndRoleAndStatus(
            UUID organizationId, Role role, MembershipStatus status);

    long countByOrganizationIdAndDepartmentIdAndStatus(
            UUID organizationId, UUID departmentId, MembershipStatus status);
}
