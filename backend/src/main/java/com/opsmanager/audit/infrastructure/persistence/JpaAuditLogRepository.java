package com.opsmanager.audit.infrastructure.persistence;

import com.opsmanager.audit.application.port.out.AuditLogRepository;
import com.opsmanager.audit.domain.model.AuditLog;
import com.opsmanager.audit.domain.model.AuditSearchCriteria;
import com.opsmanager.shared.application.PagedResult;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Repository;

/** Adaptador JPA da porta {@link AuditLogRepository}. */
@Repository
public class JpaAuditLogRepository implements AuditLogRepository {

    private final AuditLogJpaRepository repository;

    public JpaAuditLogRepository(AuditLogJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public AuditLog save(AuditLog log) {
        AuditLogEntity entity = new AuditLogEntity();
        entity.setOrganizationId(log.organizationId());
        entity.setActorId(log.actorId());
        entity.setActorEmail(log.actorEmail());
        entity.setAction(log.action());
        entity.setEntityType(log.entityType());
        entity.setEntityId(log.entityId());
        entity.setSummary(log.summary());
        entity.setBeforeState(log.beforeState());
        entity.setAfterState(log.afterState());
        entity.setIpAddress(log.ipAddress());
        entity.setUserAgent(log.userAgent());
        entity.setCorrelationId(log.correlationId());
        entity.setOccurredAt(log.occurredAt());
        return toDomain(repository.save(entity));
    }

    @Override
    public PagedResult<AuditLog> search(AuditSearchCriteria criteria) {
        Specification<AuditLogEntity> specification = toSpecification(criteria);
        Sort sort = Sort.by(Sort.Order.desc("occurredAt"), Sort.Order.desc("id"));
        Page<AuditLogEntity> page =
                repository.findAll(
                        specification, PageRequest.of(criteria.page(), criteria.size(), sort));
        List<AuditLog> content = page.getContent().stream().map(this::toDomain).toList();
        return PagedResult.of(content, criteria.page(), criteria.size(), page.getTotalElements());
    }

    @Override
    public Optional<AuditLog> findById(UUID organizationId, long id) {
        return repository.findByIdAndOrganizationId(id, organizationId).map(this::toDomain);
    }

    private static Specification<AuditLogEntity> toSpecification(AuditSearchCriteria criteria) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("organizationId"), criteria.organizationId()));
            if (criteria.actorId() != null) {
                predicates.add(cb.equal(root.get("actorId"), criteria.actorId()));
            }
            if (criteria.action() != null) {
                predicates.add(cb.equal(root.get("action"), criteria.action()));
            }
            if (criteria.entityType() != null) {
                predicates.add(cb.equal(root.get("entityType"), criteria.entityType()));
            }
            if (criteria.entityId() != null) {
                predicates.add(cb.equal(root.get("entityId"), criteria.entityId()));
            }
            if (criteria.from() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("occurredAt"), criteria.from()));
            }
            if (criteria.to() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("occurredAt"), criteria.to()));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private AuditLog toDomain(AuditLogEntity e) {
        return AuditLog.reconstitute(
                e.getId(),
                e.getOrganizationId(),
                e.getActorId(),
                e.getActorEmail(),
                e.getAction(),
                e.getEntityType(),
                e.getEntityId(),
                e.getSummary(),
                e.getBeforeState(),
                e.getAfterState(),
                e.getIpAddress(),
                e.getUserAgent(),
                e.getCorrelationId(),
                e.getOccurredAt());
    }
}
