package com.opsmanager.organizations.infrastructure.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InvitationJpaRepository extends JpaRepository<InvitationEntity, UUID> {

    Optional<InvitationEntity> findByIdAndOrganizationId(UUID id, UUID organizationId);

    Optional<InvitationEntity> findByTokenHash(String tokenHash);

    List<InvitationEntity> findByOrganizationIdOrderByCreatedAtDesc(UUID organizationId);
}
