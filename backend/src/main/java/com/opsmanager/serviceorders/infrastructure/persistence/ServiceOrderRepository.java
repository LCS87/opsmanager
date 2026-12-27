package com.opsmanager.serviceorders.infrastructure.persistence;

import com.opsmanager.serviceorders.domain.model.OrderStatus;
import com.opsmanager.serviceorders.domain.model.ServiceOrder;
import com.opsmanager.serviceorders.domain.model.ServiceOrderComment;
import com.opsmanager.serviceorders.domain.model.ServiceOrderHistory;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import jakarta.persistence.TypedQuery;
import jakarta.transaction.Transactional;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
public class ServiceOrderRepository {

    @PersistenceContext
    private EntityManager entityManager;

    @Transactional
    public ServiceOrder save(ServiceOrder order) {
        if (order.getId() == null) {
            // Gerar número da OS na criação
            if (order.getOrderNumber() == null || order.getOrderNumber().isBlank()) {
                order.setOrderNumber(generateOrderNumber());
            }
            order.setCreatedAt(LocalDateTime.now());
            order.setUpdatedAt(LocalDateTime.now());
            order.setVersion(1L);
        } else {
            ServiceOrder existing = findById(order.getId()).orElseThrow();
            order.setCreatedAt(existing.getCreatedAt());
            order.setUpdatedAt(LocalDateTime.now());
        }
        return entityManager.merge(order);
    }

    @Transactional
    public void deleteById(Long id) {
        entityManager.createQuery("DELETE FROM ServiceOrder o WHERE o.id = :id")
                .setParameter("id", id)
                .executeUpdate();
    }

    public Optional<ServiceOrder> findById(Long id) {
        return Optional.ofNullable(entityManager.find(ServiceOrder.class, id));
    }

    public List<ServiceOrder> findByRequesterId(UUID requesterId) {
        TypedQuery<ServiceOrder> query = entityManager.createQuery(
                "SELECT o FROM ServiceOrder o WHERE o.requesterId = :requesterId ORDER BY o.createdAt DESC", ServiceOrder.class);
        query.setParameter("requesterId", requesterId);
        return query.getResultList();
    }

    public List<ServiceOrder> findByDepartmentId(UUID departmentId) {
        TypedQuery<ServiceOrder> query = entityManager.createQuery(
                "SELECT o FROM ServiceOrder o WHERE o.departmentId = :departmentId ORDER BY o.createdAt DESC", ServiceOrder.class);
        query.setParameter("departmentId", departmentId);
        return query.getResultList();
    }

    public List<ServiceOrder> findByStatus(OrderStatus status) {
        TypedQuery<ServiceOrder> query = entityManager.createQuery(
                "SELECT o FROM ServiceOrder o WHERE o.status = :status ORDER BY o.createdAt DESC", ServiceOrder.class);
        query.setParameter("status", status);
        return query.getResultList();
    }

    public long countByStatus(OrderStatus status) {
        TypedQuery<Long> query = entityManager.createQuery(
                "SELECT COUNT(o) FROM ServiceOrder o WHERE o.status = :status", Long.class);
        query.setParameter("status", status);
        return query.getSingleResult();
    }

    public List<ServiceOrder> findByAssetId(UUID assetId) {
        TypedQuery<ServiceOrder> query = entityManager.createQuery(
                "SELECT o FROM ServiceOrder o WHERE o.assetId = :assetId ORDER BY o.createdAt DESC", ServiceOrder.class);
        query.setParameter("assetId", assetId);
        return query.getResultList();
    }

    public List<ServiceOrder> findPaginated(UUID organizationId, OrderStatus status, String titleQuery,
                                           Integer page, Integer size) {
        String jpql = "SELECT o FROM ServiceOrder o WHERE o.status = :status";
        java.util.Map<String, Object> params = java.util.Map.of("status", status);

        if (titleQuery != null && !titleQuery.isEmpty()) {
            jpql += " AND o.title LIKE :title";
            params.put("title", "%" + titleQuery + "%");
        }

        jpql += " ORDER BY o.createdAt DESC";

        TypedQuery<ServiceOrder> query = entityManager.createQuery(jpql, ServiceOrder.class);
        params.forEach(query::setParameter);

        if (page != null && size != null) {
            query.setFirstResult(page * size);
            query.setMaxResults(size);
        }

        return query.getResultList();
    }

    public long countPaginated(UUID organizationId, OrderStatus status, String titleQuery) {
        String jpql = "SELECT COUNT(o) FROM ServiceOrder o WHERE o.status = :status";
        java.util.Map<String, Object> params = java.util.Map.of("status", status);

        if (titleQuery != null && !titleQuery.isEmpty()) {
            jpql += " AND o.title LIKE :title";
            params.put("title", "%" + titleQuery + "%");
        }

        TypedQuery<Long> query = entityManager.createQuery(jpql, Long.class);
        params.forEach(query::setParameter);
        return query.getSingleResult();
    }

    // Helper: gerar número de OS único
    private String generateOrderNumber() {
        return "OS-" + LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyMMdd-HHmmss"));
    }

    // Helper: validar se número de OS já existe (excluindo o próprio id)
    boolean orderNumberExistsExcluding(Long id, String orderNumber) {
        return findByOrderNumber(orderNumber)
                .filter(o -> !o.getId().equals(id))
                .isPresent();
    }

    public Optional<ServiceOrder> findByOrderNumber(String orderNumber) {
        TypedQuery<ServiceOrder> query = entityManager.createQuery(
                "SELECT o FROM ServiceOrder o WHERE o.orderNumber = :orderNumber", ServiceOrder.class);
        query.setParameter("orderNumber", orderNumber);
        return query.getResultList().stream().findFirst();
    }
}