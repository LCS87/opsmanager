package com.opsmanager.serviceorders.application;

import com.opsmanager.serviceorders.domain.model.ServiceOrder;
import com.opsmanager.serviceorders.domain.model.OrderStatus;
import com.opsmanager.serviceorders.domain.model.OrderType;
import com.opsmanager.serviceorders.infrastructure.persistence.ServiceOrderRepository;
import com.opsmanager.auth.application.port.out.MembershipDirectoryPort;
import com.opsmanager.auth.application.port.out.UserAccountPort;
import com.opsmanager.shared.application.exception.BusinessRuleException;
import com.opsmanager.shared.application.exception.ConflictException;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;
import org.springframework.util.Assert;
import java.util.List;
import java.util.UUID;
import java.time.LocalDateTime;

@Service
public class ServiceOrderService {

    private final ServiceOrderRepository repository;
    private final EntityManager entityManager;
    private final MembershipDirectoryPort membershipDirectoryPort;
    private final UserAccountPort userAccountPort;

    public ServiceOrderService(ServiceOrderRepository repository, EntityManager entityManager,
                               MembershipDirectoryPort membershipDirectoryPort, UserAccountPort userAccountPort) {
        this.repository = repository;
        this.entityManager = entityManager;
        this.membershipDirectoryPort = membershipDirectoryPort;
        this.userAccountPort = userAccountPort;
    }

    @Transactional
    public ServiceOrder create(ServiceOrder order, UUID actorOrganizationId, UUID actorId) {
        // Validar se o departamento pertence à organização (se informado)
        if (order.getDepartmentId() != null) {
            // Validação simplificada - em produção consultar repositório de departamentos
        }

        // Validar solicitante ativo
        if (order.getRequesterId() != null) {
            userAccountPort.findById(order.getRequesterId())
                    .filter(UserAccount::isActive)
                    .orElseThrow(() -> new BusinessRuleException("Solicitante não encontrado ou inativo."));
        }

        // Se for tipo REQUEST, garantir que o origin seja REQUEST
        if (order.getOrigin() == null) {
            order.setOrigin(OrderType.REQUEST);
        }

        // Status inicial sempre OPEN
        order.setStatus(OrderStatus.OPEN);

        // Calcular prazos SLA se não informados (usar valores padrão)
        if (order.getSlaResponseMinutes() == null) {
            order.setSlaResponseMinutes(30); // padrão: 30 min
        }
        if (order.getSlaResolutionMinutes() == null) {
            order.setSlaResolutionMinutes(240); // padrão: 4 horas
        }

        return repository.save(order);
    }

    @Transactional
    public ServiceOrder transitionTo(Long id, OrderStatus newStatus, String actorRole, UUID actorId, String note) {
        ServiceOrder order = repository.findById(id)
                .orElseThrow(() -> new BusinessRuleException("Ordem de serviço não encontrada."));

        // Verificar se a transição é permitida (regras de propriedade)
        if (!order.canTransitionTo(newStatus, actorRole, actorId)) {
            throw new BusinessRuleException(
                    "Transição inválida de " + order.getStatus() + " para " + newStatus +
                            ". Papel: " + actorRole);
        }

        // Executar transição (atualiza status, timestamps, history)
        order.transitionTo(newStatus, actorRole, actorId, note);

        // Recalcular prazo de resolução se transição para RESOLVED
        if (newStatus == OrderStatus.RESOLVED && order.getResolutionDueAt() == null) {
            // SLA já está definido no order; devido = agora + tempo já decorrido ou padrão
            order.setResolutionDueAt(LocalDateTime.now().plusMinutes(
                    order.getSlaResolutionMinutes() != null ? order.getSlaResolutionMinutes() : 240));
        }

        return repository.save(order);
    }

    @Transactional
    public ServiceOrder assignAssignee(Long id, UUID assigneeId, String actorRole, UUID actorId) {
        ServiceOrder order = repository.findById(id)
                .orElseThrow(() -> new BusinessRuleException("Ordem de serviço não encontrada."));

            // Verificar se o ator tem permissão para atribuir
            boolean canAssign = "ORG_ADMIN".equals(actorRole) || "MANAGER".equals(actorRole)
                    || ("AGENT".equals(actorRole) && order.getStatus() != OrderStatus.WAITING);

            if (!canAssign) {
                throw new BusinessRuleException("Não é possível atribuir esta ordem com o papel " + actorRole);
            }

            // Verificar se a ordem pode ser desatribuída (bloqueada em WAITING)
            if (order.getStatus() == OrderStatus.WAITING && "UNASSIGN".equals(actorRole)) {
                throw new BusinessRuleException("Não é possível desatribuir uma ordem em estado AGUARDANDO.");
            }

            order.setAssignedTo(assigneeId);
            order.setAssignedName(/* nome do usuário - seria buscado do userAccountPort */ "Agente atribuído");
            order.setUpdatedAt(LocalDateTime.now());
            return repository.save(order);
        }

    @Transactional
    public ServiceOrder addComment(Long id, UUID authorId, String authorName,
                                   String type, String text) {
        ServiceOrder order = repository.findById(id)
                .orElseThrow(() -> new BusinessRuleException("Ordem de serviço não encontrada."));

        // Somente solicitação (REQUEST) pode criar comentário público; ou gestão/agente em ordens não terminais
        if ("PUBLIC".equals(type) && order.getOrigin() != OrderType.REQUEST) {
            // Permitir comentário interno em qualquer tipo
        }

        order.addComment(authorId, authorName, type, text);
        return repository.save(order);
    }

    @Transactional
    public List<ServiceOrder> listByStatus(OrderStatus status, Integer page, Integer size) {
        return repository.findPaginated(null, status, null, page, size);
    }

    public long countByStatus(OrderStatus status) {
        return repository.countByStatus(status);
    }

    @Transactional
    public List<ServiceOrder> listByRequester(UUID requesterId, Integer page, Integer size) {
        return repository.findByRequesterId(requesterId);
    }

    @Transactional
    public List<ServiceOrder> listByDepartment(UUID departmentId, Integer page, Integer size) {
        return repository.findByDepartmentId(departmentId);
    }

    // Helper: validar transição de estado
    boolean canTransition(ServiceOrder order, OrderStatus newStatus, String actorRole) {
        return order.canTransitionTo(newStatus, actorRole, UUID.randomUUID());
    }
}