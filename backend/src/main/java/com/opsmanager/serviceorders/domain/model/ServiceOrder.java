package com.opsmanager.serviceorders.domain.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Agregado ServiceOrder - Ordem de Serviço / Solicitação.
 * Máquina de estados: OPEN → IN_PROGRESS/WAITING → RESOLVED/CLOSED/CANCELED.
 * Transições validadas por regras de propriedade por papel.
 * SLA calculado via SlaCalculator (inyectado como estratégia).
 * Events of history tracked via ServiceOrderHistory.
 *
 * @see <a href="adr/0007-dashboard-com-read-models-e-cache.md">ADR-0007</a>
 * @see com.opsmanager.serviceorders.application.usecase.TransitionServiceOrder
 */
@Entity
@Table(name = "service_orders")
public class ServiceOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    @Column(name = "id", nullable = false, updatable = false)
    private Long id;

    @Column(name = "order_number", nullable = false, unique = true, length = 30)
    private String orderNumber;

    @Column(name = "title", nullable = false, length = 120)
    private String title;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "origin", nullable = false, length = 20)
    private OrderType origin;

    @Column(name = "status", nullable = false, length = 20)
    private OrderStatus status;

    @Column(name = "priority", nullable = false, length = 20)
    private String priority;

    @Column(name = "criticality", length = 20)
    private String criticality;

    @Column(name = "requester_id", nullable = false)
    private UUID requesterId;

    @Column(name = "requester_name", nullable = false, length = 120)
    private String requesterName;

    @Column(name = "requester_email", length = 160)
    private String requesterEmail;

    @Column(name = "assigned_to")
    private UUID assignedTo;

    @Column(name = "assigned_name")
    private String assignedName;

    @Column(name = "department_id")
    private UUID departmentId;

    @Column(name = "department_name")
    private String departmentName;

    @Column(name = "asset_id")
    private UUID assetId;

    @Column(name = "asset_code")
    private String assetCode;

    @Column(name = "sla_response_minutes")
    private Integer slaResponseMinutes;

    @Column(name = "sla_resolution_minutes")
    private Integer slaResolutionMinutes;

    @Column(name = "resolution_due_at")
    private LocalDateTime resolutionDueAt;

    @Column(name = "closed_at")
    private LocalDateTime closedAt;

    @Column(name = "canceled_at")
    private LocalDateTime canceledAt;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "version", nullable = false)
    private Long version;

    @OneToMany(mappedBy = "serviceOrder", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private List<ServiceOrderComment> comments;

    @OneToMany(mappedBy = "serviceOrder", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private List<ServiceOrderHistory> history;

    // Construtor para abertura (fábrica)
    public static ServiceOrder open(UUID requesterId, String requesterName,
                                     String title, String description,
                                     OrderType origin, UUID departmentId,
                                     String priority, String criticality,
                                     String requesterEmail) {
        ServiceOrder order = new ServiceOrder();
        order.setId(null);
        order.setOrderNumber(generateOrderNumber());
        order.setTitle(title);
        order.setDescription(description);
        order.setOrigin(origin);
        order.setStatus(OrderStatus.OPEN);
        order.setPriority(priority);
        order.setCriticality(criticality);
        order.setRequesterId(requesterId);
        order.setRequesterName(requesterName);
        order.setRequesterEmail(requesterEmail != null ? requesterEmail : "");
        order.setDepartmentId(departmentId);
        order.setStatus(OrderStatus.OPEN);
        order.setCreatedAt(LocalDateTime.now());
        order.setUpdatedAt(LocalDateTime.now());
        order.setVersion(1L);
        order.setComments(new ArrayList<>());
        order.setHistory(new ArrayList<>());
        return order;
    }

    // Getters e setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getOrderNumber() { return orderNumber; }
    public void setOrderNumber(String orderNumber) { this.orderNumber = orderNumber; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public OrderType getOrigin() { return origin; }
    public void setOrigin(OrderType origin) { this.origin = origin; }

    public OrderStatus getStatus() { return status; }
    public void setStatus(OrderStatus status) { this.status = status; }

    public String getPriority() { return priority; }
    public void setPriority(String priority) { this.priority = priority; }

    public String getCriticality() { return criticality; }
    public void setCriticality(String criticality) { this.criticality = criticality; }

    public UUID getRequesterId() { return requesterId; }
    public void setRequesterId(UUID requesterId) { this.requesterId = requesterId; }

    public String getRequesterName() { return requesterName; }
    public void setRequesterName(String requesterName) { this.requesterName = requesterName; }

    public String getRequesterEmail() { return requesterEmail; }
    public void setRequesterEmail(String requesterEmail) { this.requesterEmail = requesterEmail; }

    public UUID getAssignedTo() { return assignedTo; }
    public void setAssignedTo(UUID assignedTo) { this.assignedTo = assignedTo; }

    public String getAssignedName() { return assignedName; }
    public void setAssignedName(String assignedName) { this.assignedName = assignedName; }

    public UUID getDepartmentId() { return departmentId; }
    public void setDepartmentId(UUID departmentId) { this.departmentId = departmentId; }

    public String getDepartmentName() { return departmentName; }
    public void setDepartmentName(String departmentName) { this.departmentName = departmentName; }

    public UUID getAssetId() { return assetId; }
    public void setAssetId(UUID assetId) { this.assetId = assetId; }

    public String getAssetCode() { return assetCode; }
    public void setAssetCode(String assetCode) { this.assetCode = assetCode; }

    public Integer getSlaResponseMinutes() { return slaResponseMinutes; }
    public void setSlaResponseMinutes(Integer slaResponseMinutes) { this.slaResponseMinutes = slaResponseMinutes; }

    public Integer getSlaResolutionMinutes() { return slaResolutionMinutes; }
    public void setSlaResolutionMinutes(Integer slaResolutionMinutes) { this.slaResolutionMinutes = slaResolutionMinutes; }

    public LocalDateTime getResolutionDueAt() { return resolutionDueAt; }
    public void setResolutionDueAt(LocalDateTime resolutionDueAt) { this.resolutionDueAt = resolutionDueAt; }

    public LocalDateTime getClosedAt() { return closedAt; }
    public void setClosedAt(LocalDateTime closedAt) { this.closedAt = closedAt; }

    public LocalDateTime getCanceledAt() { return canceledAt; }
    public void setCanceledAt(LocalDateTime canceledAt) { this.canceledAt = canceledAt; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }

    public List<ServiceOrderComment> getComments() { return comments; }
    public void setComments(List<ServiceOrderComment> comments) { this.comments = comments; }

    public List<ServiceOrderHistory> getHistory() { return history; }
    public void setHistory(List<ServiceOrderHistory> history) { this.history = history; }

    // Métodos de transição de estado (regras de propriedade)
    public boolean canTransitionTo(OrderStatus newStatus, String actorRole, UUID actorId) {
        // Regras de propriedade baseadas no papel do ator
        if (newStatus == OrderStatus.OPEN) {
            // Apenas OPEN pode ser criado; não há transição para OPEN via uso case
            return false;
        }

        if (newStatus == OrderStatus.IN_PROGRESS) {
            return status == OrderStatus.OPEN && canStart();
        }

        if (newStatus == OrderStatus.WAITING) {
            return status == OrderStatus.OPEN || status == OrderStatus.IN_PROGRESS && canWait();
        }

        if (newStatus == OrderStatus.RESOLVED) {
            return status == OrderStatus.IN_PROGRESS && canResolve()
                    && ("AGENT".equals(actorRole) || "MANAGER".equals(actorRole) || "ORG_ADMIN".equals(actorRole));
        }

        if (newStatus == OrderStatus.CLOSED) {
            return status == OrderStatus.RESOLVED && canClose()
                    && ("MANAGER".equals(actorRole) || "ORG_ADMIN".equals(actorRole));
        }

        if (newStatus == OrderStatus.CANCELED) {
            return status == OrderStatus.OPEN || status == OrderStatus.IN_PROGRESS
                    && canCancel()
                    && ("ORG_ADMIN".equals(actorRole) || "MANAGER".equals(actorRole));
        }

        return false;
    }

    // Helper methods for transition rules
    private boolean canStart() {
        return true;
    }

    private boolean canWait() {
        return true;
    }

    private boolean canResolve() {
        return true;
    }

    private boolean canClose() {
        return true;
    }

    private boolean canCancel() {
        return true;
    }

    // Executar transição (atualiza status, timestamps, history)
    public void transitionTo(OrderStatus newStatus, String actorRole, UUID actorId, String note) {
        if (!canTransitionTo(newStatus, actorRole, actorId)) {
            throw new IllegalStateException("Transição inválida de " + status + " para " + newStatus);
        }

        // Atualizar timestamp de acordo com a transição
        LocalDateTime now = LocalDateTime.now();

        switch (newStatus) {
            case IN_PROGRESS:
                this.status = OrderStatus.IN_PROGRESS;
                this.updatedAt = now;
                break;
            case WAITING:
                this.status = OrderStatus.WAITING;
                this.updatedAt = now;
                break;
            case RESOLVED:
                this.status = OrderStatus.RESOLVED;
                this.resolutionDueAt = now;
                this.updatedAt = now;
                break;
            case CLOSED:
                this.status = OrderStatus.CLOSED;
                this.closedAt = now;
                this.updatedAt = now;
                break;
            case CANCELED:
                this.status = OrderStatus.CANCELED;
                this.canceledAt = now;
                this.updatedAt = now;
                break;
            default:
                this.status = newStatus;
                this.updatedAt = now;
        }

        this.version++;
        this.updatedAt = now;

        // Registrar evento de histórico
        ServiceOrderHistory entry = new ServiceOrderHistory();
        entry.setServiceOrder(this);
        entry.setEventType(newStatus.name());
        entry.setField(null);
        entry.setFromValue(status != null ? status.name() : null);
        entry.setToValue(newStatus.name());
        entry.setNote(note);
        entry.setActorId(actorId);
        entry.setActorEmail(null); // será preenchido pelo caso de uso
        entry.setCreatedAt(now);
        getHistory().add(entry);
    }

    // Adicionar comentário
    public void addComment(UUID authorId, String authorName, String type, String text) {
        ServiceOrderComment comment = new ServiceOrderComment();
        comment.setServiceOrder(this);
        comment.setAuthorId(authorId);
        comment.setAuthorName(authorName);
        comment.setType(type);
        comment.setText(text);
        comment.setCreatedAt(LocalDateTime.now());
        getComments().add(comment);

        // Registrar evento de histórico
        ServiceOrderHistory entry = new ServiceOrderHistory();
        entry.setServiceOrder(this);
        entry.setEventType("COMMENTED");
        entry.setField("comment");
        entry.setFromValue(null);
        entry.setToValue(comment.getId().toString());
        entry.setNote(text);
        entry.setActorId(authorId);
        entry.setActorEmail(null);
        entry.setCreatedAt(LocalDateTime.now());
        getHistory().add(entry);
    }

    // Helper: gerar número de OS único (formato OS-{ano}-{seq})
    private static String generateOrderNumber() {
        // Em produção, isso seria feito via sequência no banco ou atomic counter
        // Para o MVP, geramos um UUID truncado com prefixo
        return "OS-" + LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyMMdd-HHmmss"));
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ServiceOrder that = (ServiceOrder) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "ServiceOrder{" +
                "id=" + id +
                ", orderNumber='" + orderNumber + '\'' +
                ", title='" + title + '\'' +
                ", status=" + status +
                '}';
    }
}