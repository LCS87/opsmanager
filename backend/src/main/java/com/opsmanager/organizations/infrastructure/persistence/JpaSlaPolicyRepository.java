package com.opsmanager.organizations.infrastructure.persistence;

import com.opsmanager.organizations.domain.model.SlaPolicy;
import com.opsmanager.organizations.domain.port.SlaPolicyRepository;
import com.opsmanager.shared.domain.model.Priority;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

/** Adaptador JPA da porta {@link SlaPolicyRepository}. */
@Repository
public class JpaSlaPolicyRepository implements SlaPolicyRepository {

    private final SlaPolicyJpaRepository repository;

    public JpaSlaPolicyRepository(SlaPolicyJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public List<SlaPolicy> findByOrganization(UUID organizationId) {
        return repository.findByOrganizationId(organizationId).stream()
                .map(JpaSlaPolicyRepository::toDomain)
                .toList();
    }

    @Override
    public Optional<SlaPolicy> findByOrganizationAndPriority(
            UUID organizationId, Priority priority) {
        return repository
                .findByOrganizationIdAndPriority(organizationId, priority)
                .map(JpaSlaPolicyRepository::toDomain);
    }

    @Override
    public List<SlaPolicy> saveAll(List<SlaPolicy> policies) {
        return policies.stream().map(this::save).toList();
    }

    @Override
    public SlaPolicy save(SlaPolicy policy) {
        SlaPolicyEntity entity =
                repository
                        .findByOrganizationIdAndPriority(policy.organizationId(), policy.priority())
                        .filter(existing -> existing.getId().equals(policy.id()))
                        .orElseGet(() -> {
                            SlaPolicyEntity created = new SlaPolicyEntity(policy.id());
                            created.setOrganizationId(policy.organizationId());
                            created.setPriority(policy.priority());
                            return created;
                        });
        entity.setResponseMinutes(policy.responseMinutes());
        entity.setResolutionMinutes(policy.resolutionMinutes());
        entity.setUpdatedAt(policy.updatedAt());
        entity.setUpdatedBy(policy.updatedBy());
        return toDomain(repository.save(entity));
    }

    private static SlaPolicy toDomain(SlaPolicyEntity e) {
        return SlaPolicy.reconstitute(
                e.getId(),
                e.getOrganizationId(),
                e.getPriority(),
                e.getResponseMinutes(),
                e.getResolutionMinutes(),
                e.getUpdatedAt(),
                e.getUpdatedBy());
    }
}
