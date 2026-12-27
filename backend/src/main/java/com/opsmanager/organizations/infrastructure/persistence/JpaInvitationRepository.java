package com.opsmanager.organizations.infrastructure.persistence;

import com.opsmanager.organizations.domain.model.Invitation;
import com.opsmanager.organizations.domain.port.InvitationRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

/** Adaptador JPA da porta {@link InvitationRepository}. */
@Repository
public class JpaInvitationRepository implements InvitationRepository {

    private final InvitationJpaRepository repository;

    public JpaInvitationRepository(InvitationJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<Invitation> findById(UUID organizationId, UUID id) {
        return repository
                .findByIdAndOrganizationId(id, organizationId)
                .map(JpaInvitationRepository::toDomain);
    }

    @Override
    public Optional<Invitation> findByTokenHash(String tokenHash) {
        return repository.findByTokenHash(tokenHash).map(JpaInvitationRepository::toDomain);
    }

    @Override
    public List<Invitation> findByOrganization(UUID organizationId) {
        return repository.findByOrganizationIdOrderByCreatedAtDesc(organizationId).stream()
                .map(JpaInvitationRepository::toDomain)
                .toList();
    }

    @Override
    public Invitation save(Invitation invitation) {
        InvitationEntity entity =
                repository
                        .findByIdAndOrganizationId(invitation.id(), invitation.organizationId())
                        .orElseGet(() -> {
                            InvitationEntity created = new InvitationEntity(invitation.id());
                            created.setOrganizationId(invitation.organizationId());
                            created.setTokenHash(invitation.tokenHash());
                            created.setInvitedBy(invitation.invitedBy());
                            created.setExpiresAt(invitation.expiresAt());
                            created.setCreatedAt(invitation.createdAt());
                            return created;
                        });
        entity.setEmail(invitation.email());
        entity.setRole(invitation.role());
        entity.setDepartmentId(invitation.departmentId());
        entity.setAcceptedAt(invitation.acceptedAt());
        entity.setRevokedAt(invitation.revokedAt());
        entity.setUpdatedAt(invitation.updatedAt());
        return toDomain(repository.save(entity));
    }

    private static Invitation toDomain(InvitationEntity e) {
        return Invitation.reconstitute(
                e.getId(),
                e.getOrganizationId(),
                e.getEmail(),
                e.getRole(),
                e.getDepartmentId(),
                e.getTokenHash(),
                e.getInvitedBy(),
                e.getExpiresAt(),
                e.getAcceptedAt(),
                e.getRevokedAt(),
                e.getCreatedAt(),
                e.getUpdatedAt());
    }
}
