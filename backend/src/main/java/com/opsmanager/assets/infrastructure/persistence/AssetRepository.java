package com.opsmanager.assets.infrastructure.persistence;

import com.opsmanager.assets.domain.model.Asset;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class AssetRepository {

    @PersistenceContext
    private EntityManager entityManager;

    @Transactional
    public Asset save(Asset asset) {
        return entityManager.merge(asset);
    }

    @Transactional
    public void deleteById(Long id) {
        entityManager.createQuery("DELETE FROM Asset a WHERE a.id = :id")
                .setParameter("id", id)
                .executeUpdate();
    }

    public Optional<Asset> findById(Long id) {
        return Optional.ofNullable(entityManager.find(Asset.class, id));
    }

    public List<Asset> findByOrganizationId(UUID organizationId) {
        TypedQuery<Asset> query = entityManager.createQuery(
                "SELECT a FROM Asset a WHERE a.organizationId = :orgId ORDER BY a.code", Asset.class);
        query.setParameter("orgId", organizationId);
        return query.getResultList();
    }

    public Optional<Asset> findByCode(String code) {
        TypedQuery<Asset> query = entityManager.createQuery(
                "SELECT a FROM Asset a WHERE a.code = :code", Asset.class);
        query.setParameter("code", code);
        return query.getResultList().stream().findFirst();
    }

    public List<Asset> findActiveByOrganization(UUID organizationId) {
        TypedQuery<Asset> query = entityManager.createQuery(
                "SELECT a FROM Asset a WHERE a.organizationId = :orgId AND a.status = 'ACTIVE'", Asset.class);
        query.setParameter("orgId", organizationId);
        return query.getResultList();
    }

    public long countByOrganization(UUID organizationId) {
        TypedQuery<Long> query = entityManager.createQuery(
                "SELECT COUNT(a) FROM Asset a WHERE a.organizationId = :orgId", Long.class);
        query.setParameter("orgId", organizationId);
        return query.getSingleResult();
    }

    public Optional<Asset> findBySerialNumberAndOrganization(String serialNumber, UUID organizationId) {
        TypedQuery<Asset> query = entityManager.createQuery(
                "SELECT a FROM Asset a WHERE a.serialNumber = :serial AND a.organizationId = :org", Asset.class);
        query.setParameter("serial", serialNumber);
        query.setParameter("org", organizationId);
        return query.getResultList().stream().findFirst();
    }

    public Optional<Asset> findByCodeAndOrganization(String code, UUID organizationId) {
        TypedQuery<Asset> query = entityManager.createQuery(
                "SELECT a FROM Asset a WHERE a.code = :code AND a.organizationId = :org", Asset.class);
        query.setParameter("code", code);
        query.setParameter("org", organizationId);
        return query.getResultList().stream().findFirst();
    }
}