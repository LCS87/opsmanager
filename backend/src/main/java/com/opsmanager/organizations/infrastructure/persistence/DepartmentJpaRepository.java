package com.opsmanager.organizations.infrastructure.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DepartmentJpaRepository extends JpaRepository<DepartmentEntity, UUID> {

    Optional<DepartmentEntity> findByIdAndOrganizationId(UUID id, UUID organizationId);

    Optional<DepartmentEntity> findByOrganizationIdAndNameIgnoreCase(
            UUID organizationId, String name);

    List<DepartmentEntity> findByOrganizationIdOrderByNameAsc(UUID organizationId);
}
