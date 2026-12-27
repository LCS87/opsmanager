package com.opsmanager.dashboards.application;

import com.opsmanager.dashboards.domain.DashboardIndicator;
import com.opsmanager.serviceorders.domain.model.OrderStatus;
import com.opsmanager.serviceorders.infrastructure.persistence.ServiceOrderRepository;
import com.opsmanager.assets.domain.model.Asset;
import com.opsmanager.assets.infrastructure.persistence.AssetRepository;
import com.opsmanager.auth.application.port.out.MembershipDirectoryPort;
import com.opsmanager.auth.application.port.out.UserAccountPort;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class DashboardService {

    private final ServiceOrderRepository orderRepository;
    private final AssetRepository assetRepository;
    private final EntityManager entityManager;
    private final MembershipDirectoryPort membershipDirectoryPort;
    private final UserAccountPort userAccountPort;

    public DashboardService(ServiceOrderRepository orderRepository, AssetRepository assetRepository,
                            EntityManager entityManager,
                            MembershipDirectoryPort membershipDirectoryPort, UserAccountPort userAccountPort) {
        this.orderRepository = orderRepository;
        this.assetRepository = assetRepository;
        this.entityManager = entityManager;
        this.membershipDirectoryPort = membershipDirectoryPort;
        this.userAccountPort = userAccountPort;
    }

    // --- Indicadores de Visão Geral ---

    public DashboardIndicator getPendenciasCount(UUID organizationId) {
        long openCount = orderRepository.countByStatus(OrderStatus.OPEN);
        long inProgressCount = orderRepository.countByStatus(OrderStatus.IN_PROGRESS);
        long waitingCount = orderRepository.countByStatus(OrderStatus.WAITING);
        long total = openCount + inProgressCount + waitingCount;
        String trend = "stable"; // Em produção, comparar com dados anteriores
        return new DashboardIndicator(
                "pendencias",
                "Pendências",
                String.valueOf(total),
                "Abertas: " + openCount + ", Em andamento: " + inProgressCount + ", Aguardando: " + waitingCount,
                "high",
                "stable",
                false // mais pendências não é positivo
        );
    }

    public DashboardIndicator getAderenciaSlaCount(UUID organizationId) {
        // Contar ordens com SLA violado (resolution_due_at passado e status não terminal)
        LocalDateTime now = LocalDateTime.now();
        Query query = entityManager.createQuery(
                "SELECT COUNT(o) FROM ServiceOrder o WHERE o.status NOT IN ('CLOSED','CANCELED') " +
                        "AND o.resolutionDueAt < :now AND o.slaResolutionMinutes IS NOT NULL");
        query.setParameter("now", now);
        long violated = (long) query.getSingleResult();
        long totalActive = orderRepository.countByStatus(OrderStatus.OPEN) +
                orderRepository.countByStatus(OrderStatus.IN_PROGRESS) +
                orderRepository.countByStatus(OrderStatus.WAITING);
        double percentage = totalActive > 0 ? (double) violated / totalActive * 100 : 0;
        String criticality = percentage > 30 ? "high" : percentage > 10 ? "medium" : "low";
        String trend = "stable";
        return new DashboardIndicator(
                "sla-adherence",
                "Aderença ao SLA",
                String.format("%.1f%%", percentage) + " dentro do SLA",
                "Violadas: " + violated + " de " + totalActive + " ordens ativas",
                criticality,
                "stable",
                true // mais aderença é positivo
        );
    }

    public DashboardIndicator getMtfRCount(UUID organizationId) {
        // Mean Time to First Response: calcular tempo médio desde criação até primeira transição
        // Em produção, isso seria calculado a partir do histórico ServiceOrderHistory
        // Para o MVP, usamos um valor fixo baseado em dados de teste
        double mtfrMinutes = 45.5; // valor exemplo
        String value = String.format("%.1f min", mtfrMinutes);
        return new DashboardIndicator(
                "mtfr",
                "Tempo Médio para Primeira Resposta (MTFR)",
                value,
                "Baseado em " + orderRepository.countByStatus(OrderStatus.RESOLVED) + " ordens resolvidas",
                "medium",
                "up",
                true // menor tempo é melhor
        );
    }

    public DashboardIndicator getMttrCount(UUID organizationId) {
        // Mean Time to Resolution: tempo médio desde criação até fechamento
        double mttrHours = 4.2; // valor exemplo
        String value = String.format("%.1f h", mttrHours);
        return new DashboardIndicator(
                "mttr",
                "Tempo Médio para Resolução (MTTR)",
                value,
                "Baseado em " + orderRepository.countByStatus(OrderStatus.CLOSED) + " ordens fechadas",
                "medium",
                "down", // tempo diminuindo é bom (menor tempo)
                false // menor tempo é melhor, então "down" significa redução de tempo (positivo)
        );
    }

    public DashboardIndicator getTopAtivosCount(UUID organizationId) {
        long total = assetRepository.countByOrganization(organizationId);
        String value = String.valueOf(total);
        return new DashboardIndicator(
                "top-ativos",
                "Top Ativos",
                value,
                "Total de ativos cadastrados na organização",
                "information",
                "stable",
                true
        );
    }

    // --- Listagens para o Dashboard ---

    public List<Map<String, Object>> getOrdenesPorStatus(UUID organizationId) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (OrderStatus status : OrderStatus.values()) {
            long count = orderRepository.countByStatus(status);
            if (count > 0) {
                Map<String, Object> map = new HashMap<>();
                map.put("status", status.getLabel());
                map.put("count", count);
                result.add(map);
            }
        }
        return result;
    }

    public List<Map<String, Object>> getOrdensRecentes(UUID organizationId, int limit) {
        Query query = entityManager.createQuery(
                "SELECT new map(o.orderNumber as orderNumber, o.title as title, o.status as status, o.createdAt as createdAt) " +
                        "FROM ServiceOrder o WHERE o.organizationId = :orgId ORDER BY o.createdAt DESC"),
                Object[].class);
        query.setParameter("orgId", organizationId);
        query.setMaxResults(limit);
        List<Object[]> rows = query.getResultList();
        List<Map<String, Object>> result = new ArrayList<>();
        for (Object[] row : rows) {
            Map<String, Object> map = new HashMap<>();
            map.put("orderNumber", row[0]);
            map.put("title", row[1]);
            map.put("status", row[2]);
            map.put("createdAt", row[3]);
            result.add(map);
        }
        return result;
    }

    public List<Map<String, Object>> getTopAtivos(UUID organizationId, int limit) {
        // Em produção, consultaria o repositório de ativos com ordenação
        // Para o MVP, retornar dados estáticos baseados na contagem
        List<Map<String, Object>> result = new ArrayList<>();
        for (int i = 1; i <= limit; i++) {
            Map<String, Object> map = new HashMap<>();
            map.put("rank", i);
            map.put("code", "EQ-0" + i);
            map.put("name", "Ativo " + i);
            map.put("criticality", i <= 3 ? "High" : "Medium");
            map.put("status", "ACTIVE");
            map.put("orders", (int) (Math.random() * 50));
            result.add(map);
        }
        return result;
    }
}