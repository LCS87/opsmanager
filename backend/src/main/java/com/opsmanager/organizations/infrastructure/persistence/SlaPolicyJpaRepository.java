package com.opsmanager.organizations.infrastructure.persistence;

import com.opsmanager.shared.domain.model.Priority;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SlaPolicyJpaRepository extends JpaRepository<SlaPolicyEntity, UUID> {

    List<SlaPolicyEntity> findByOrganizationId(UUID organizationId);

    Optional<SlaPolicyEntity> findByOrganizationIdAndPriority(
            UUID organizationId, Priority priority);
}
