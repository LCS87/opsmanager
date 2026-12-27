package com.opsmanager.organizations.infrastructure.persistence;

import com.opsmanager.organizations.domain.model.Organization;
import com.opsmanager.organizations.domain.port.OrganizationRepository;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

/** Adaptador JPA da porta {@link OrganizationRepository}. */
@Repository
public class JpaOrganizationRepository implements OrganizationRepository {

    private final OrganizationJpaRepository repository;

    public JpaOrganizationRepository(OrganizationJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<Organization> findById(UUID id) {
        return repository.findById(id).map(JpaOrganizationRepository::toDomain);
    }

    @Override
    public boolean existsBySlug(String slug) {
        return repository.existsBySlug(slug);
    }

    @Override
    public Organization save(Organization organization) {
        OrganizationEntity entity =
                repository
                        .findById(organization.id())
                        .orElseGet(() -> new OrganizationEntity(organization.id()));
        entity.setName(organization.name());
        entity.setSlug(organization.slug());
        entity.setDocument(organization.document());
        entity.setTimezone(organization.timezone());
        entity.setStatus(organization.status());
        entity.setCreatedAt(organization.createdAt());
        entity.setUpdatedAt(organization.updatedAt());
        return toDomain(repository.save(entity));
    }

    private static Organization toDomain(OrganizationEntity e) {
        return Organization.reconstitute(
                e.getId(),
                e.getName(),
                e.getSlug(),
                e.getDocument(),
                e.getTimezone(),
                e.getStatus(),
                e.getCreatedAt(),
                e.getUpdatedAt());
    }
}
