package com.opsmanager.organizations.infrastructure.persistence;

import com.opsmanager.organizations.domain.model.Membership;
import com.opsmanager.organizations.domain.model.MembershipStatus;
import com.opsmanager.organizations.domain.port.MembershipRepository;
import com.opsmanager.shared.domain.security.Role;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

/** Adaptador JPA da porta {@link MembershipRepository}. */
@Repository
public class JpaMembershipRepository implements MembershipRepository {

    private final MembershipJpaRepository repository;

    public JpaMembershipRepository(MembershipJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<Membership> findById(UUID organizationId, UUID membershipId) {
        return repository
                .findByIdAndOrganizationId(membershipId, organizationId)
                .map(JpaMembershipRepository::toDomain);
    }

    @Override
    public Optional<Membership> findByOrganizationAndUser(UUID organizationId, UUID userId) {
        return repository
                .findByOrganizationIdAndUserId(organizationId, userId)
                .map(JpaMembershipRepository::toDomain);
    }

    @Override
    public long countActiveByOrganizationAndRole(UUID organizationId, Role role) {
        return repository.countByOrganizationIdAndRoleAndStatus(
                organizationId, role, MembershipStatus.ACTIVE);
    }

    @Override
    public long countActiveByOrganizationAndDepartment(UUID organizationId, UUID departmentId) {
        return repository.countByOrganizationIdAndDepartmentIdAndStatus(
                organizationId, departmentId, MembershipStatus.ACTIVE);
    }

    @Override
    public Membership save(Membership membership) {
        MembershipEntity entity =
                repository
                        .findByIdAndOrganizationId(membership.id(), membership.organizationId())
                        .orElseGet(() -> {
                            MembershipEntity created = new MembershipEntity(membership.id());
                            created.setOrganizationId(membership.organizationId());
                            created.setUserId(membership.userId());
                            created.setCreatedAt(membership.createdAt());
                            return created;
                        });
        entity.setDepartmentId(membership.departmentId());
        entity.setRole(membership.role());
        entity.setStatus(membership.status());
        entity.setUpdatedAt(membership.updatedAt());
        // O flush imediato garante que a leitura subsequente do read model (SQL nativo via
        // MemberQueryPort, na mesma transação) enxergue a alteração recém-salva.
        return toDomain(repository.saveAndFlush(entity));
    }

    private static Membership toDomain(MembershipEntity e) {
        return Membership.reconstitute(
                e.getId(),
                e.getOrganizationId(),
                e.getUserId(),
                e.getDepartmentId(),
                e.getRole(),
                e.getStatus(),
                e.getCreatedAt(),
                e.getUpdatedAt());
    }
}
