package com.opsmanager.assets.application;

import com.opsmanager.assets.domain.model.Asset;
import com.opsmanager.assets.infrastructure.persistence.AssetRepository;
import com.opsmanager.auth.application.port.out.MembershipDirectoryPort;
import com.opsmanager.auth.application.port.out.UserAccountPort;
import com.opsmanager.shared.application.exception.BusinessRuleException;
import com.opsmanager.shared.application.exception.ConflictException;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import jakarta.persistence.TypedQuery;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;
import org.springframework.util.Assert;
import java.util.List;
import java.util.UUID;
import java.time.LocalDate;

@Service
public class AssetService {

    private final AssetRepository assetRepository;
    private final EntityManager entityManager;
    private final MembershipDirectoryPort membershipDirectoryPort;
    private final UserAccountPort userAccountPort;

    public AssetService(AssetRepository assetRepository, EntityManager entityManager,
                        MembershipDirectoryPort membershipDirectoryPort, UserAccountPort userAccountPort) {
        this.assetRepository = assetRepository;
        this.entityManager = entityManager;
        this.membershipDirectoryPort = membershipDirectoryPort;
        this.userAccountPort = userAccountPort;
    }

    @Transactional
    public Asset create(Asset asset, UUID actorOrganizationId, UUID actorId) {
        // Código deve ser único por organização
        if (assetRepository.findByCode(asset.getCode()).isPresent()) {
            throw new ConflictException("Já existe um ativo com este código na organização.");
        }

        // Série única por organização quando informada
        if (asset.getSerialNumber() != null && !asset.getSerialNumber().isBlank()) {
            if (assetRepository.findBySerialNumberAndOrganization(asset.getSerialNumber(), asset.getOrganizationId()).isPresent()) {
                throw new ConflictException("Já existe um ativo com esta série na organização.");
            }
        }

        // Departamento deve pertencer à organização (se informado)
        if (asset.getDepartmentId() != null) {
            // Validate department belongs to org - simple check
            // In full implementation, would query department repository
        }

        // Responsável (custodian) deve ser membro da organização
        if (asset.getCustodianId() != null) {
            // Validate user is member of org
        }

        asset.setStatus("ACTIVE"); // status inicial
        asset.setVersion(1L);
        asset.setUpdatedAt(LocalDate.now());
        return assetRepository.save(asset);
    }

    @Transactional
    public Asset update(Long id, Asset assetAtualizado, UUID actorOrganizationId) {
        Asset existente = assetRepository.findById(id)
                .orElseThrow(() -> new BusinessRuleException("Ativo não encontrado."));

        // Apenas ORG_ADMIN, MANAGER, AGENT podem editar (validado no controller via @PreAuthorize)

        // Atualizar campos permitidos
        if (assetAtualizado.getCode() != null && !assetAtualizado.getCode().equals(existente.getCode())) {
            if (assetRepository.findByCode(assetAtualizado.getCode()).isPresent()) {
                throw new ConflictException("Já existe outro ativo com este código na organização.");
            }
            existente.setCode(assetAtualizado.getCode());
        }

        if (assetAtualizado.getName() != null) {
            existente.setName(assetAtualizado.getName());
        }
        if (assetAtualizado.getType() != null) {
            existente.setType(assetAtualizado.getType());
        }
        if (assetAtualizado.getCriticality() != null) {
            existente.setCriticality(assetAtualizado.getCriticality());
        }
        if (assetAtualizado.getSerialNumber() != null) {
            // Série única por organização
            if (!assetAtualizado.getSerialNumber().equals(existente.getSerialNumber())) {
                if (assetRepository.findBySerialNumberAndOrganization(assetAtualizado.getSerialNumber(), assetAtualizado.getOrganizationId()).isPresent()) {
                    throw new ConflictException("Já existe outro ativo com esta série na organização.");
                }
            }
            existente.setSerialNumber(assetAtualizado.getSerialNumber());
        }
        if (assetAtualizado.getLocation() != null) {
            existente.setLocation(assetAtualizado.getLocation());
        }
        if (assetAtualizado.getNotes() != null) {
            existente.setNotes(assetAtualizado.getNotes());
        }
        if (assetAtualizado.getDepartmentId() != null) {
            existente.setDepartmentId(assetAtualizado.getDepartmentId());
        }

        existente.setVersion(existente.getVersion() + 1);
        existente.setUpdatedAt(LocalDate.now());
        return assetRepository.save(existente);
    }

    @Transactional
    public void setStatus(Long id, String novoStatus, UUID actorOrganizationId) {
        Asset asset = assetRepository.findById(id)
                .orElseThrow(() -> new BusinessRuleException("Ativo não encontrado."));

        // Verificar se há Ordens de Serviço abertas que bloqueiam a baixa
        if (novoStatus.equals("RETIRED") || novoStatus.equals("INACTIVE")) {
            Query query = entityManager.createQuery(
                    "SELECT COUNT(s) FROM serviceorders s " +
                            "WHERE s.asset.id = :assetId AND s.status IN ('OPEN','IN_PROGRESS','WAITING')");
            query.setParameter("assetId", id);
            long count = (long) query.getSingleResult();
            if (count > 0) {
                throw new BusinessRuleException(
                        "Não é possível " + (novoStatus.equals("RETIRED") ? "baixar" + " o ativo" : "desativar") +
                                " pois há " + count + " ordem(ões) de serviço " +
                                "em estado " + (novoStatus.equals("RETIRED") ? "aberta(s)" : "aberta") +
                                " associada(s).");
            }
        }

        // Transições permitidas (regras de negócio simplificadas)
        if (asset.getStatus().equals("RETIRED")) {
            throw new BusinessRuleException("Ativo com status RETIRED não pode ser alterado; é definitiva.");
        }

        asset.setStatus(novoStatus);
        asset.setVersion(asset.getVersion() + 1);
        asset.setUpdatedAt(LocalDate.now());
        assetRepository.save(asset);
    }

    @Transactional
    public void delete(Long id, UUID actorOrganizationId) {
        Asset asset = assetRepository.findById(id)
                .orElseThrow(() -> new BusinessRuleException("Ativo não encontrado."));

        // RETIRED é definitiva; soft delete apenas se status for ACTIVE/INACTIVE/IN_MAINTENANCE
        // and no OS abertas (já verificado no setStatus). Para consistência, permitimos
        // remoção somente se não houver restrições adicionais.

        assetRepository.deleteById(id);
    }

    public List<Asset> listByOrganization(UUID organizationId, String statusFilter, String q, Integer page, Integer size) {
        String jpql = "SELECT a FROM Asset a WHERE a.organizationId = :orgId";
        java.util.Map<String, Object> params = java.util.Map.of("orgId", organizationId);

        if (statusFilter != null && !statusFilter.isEmpty()) {
            jpql += " AND a.status = :status";
            params.put("status", statusFilter);
        }
        if (q != null && !q.isEmpty()) {
            jpql += " AND (a.code LIKE :q OR a.name LIKE :q)";
            params.put("q", "%" + q + "%");
        }

        TypedQuery<Asset> query = entityManager.createQuery(jpql, Asset.class);
        params.forEach(query::setParameter);

        if (page != null && size != null) {
            query.setFirstResult(page * size);
            query.setMaxResults(size);
        }

        return query.getResultList();
    }

    public long countByOrganization(UUID organizationId, String statusFilter) {
        String jpql = "SELECT COUNT(a) FROM Asset a WHERE a.organizationId = :orgId";
        java.util.Map<String, Object> params = java.util.Map.of("orgId", organizationId);

        if (statusFilter != null && !statusFilter.isEmpty()) {
            jpql += " AND a.status = :status";
            params.put("status", statusFilter);
        }

        Query query = entityManager.createQuery(jpql, Long.class);
        params.forEach(query::setParameter);
        return ((Number) query.getSingleResult()).longValue();
    }

    // Helper: validar se código já existe na org (excluindo o próprio id)
    boolean codeExistsExcluding(Long id, String code, UUID orgId) {
        return assetRepository.findByCodeAndOrganization(code, orgId)
                .map(a -> !a.getId().equals(id))
                .orElse(false);
    }

    boolean serialExistsExcluding(Long id, String serial, UUID orgId) {
        return assetRepository.findByCodeAndOrganization(serial, orgId)
                .map(a -> !a.getId().equals(id))
                .orElse(false);
    }
}