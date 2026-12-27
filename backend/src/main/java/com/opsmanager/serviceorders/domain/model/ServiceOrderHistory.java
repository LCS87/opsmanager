package com.opsmanager.serviceorders.domain.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Registro de histórico de uma Ordem de Serviço.
 * Cada transição de estado, comentário ou mudança de atribuição gera um registro.
 * A tabela é append-only; não há UPDATE/DELETE pela aplicação.
 */
@Entity
@Table(name = "service_order_history")
public class ServiceOrderHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    @Column(name = "id", nullable = false, updatable = false)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "service_order_id", nullable = false)
    private ServiceOrder serviceOrder;

    @Column(name = "event_type", nullable = false, length = 30)
    private String eventType; // "OPEN", "START", "WAIT", "RESOLVE", "CLOSE", "CANCEL", "COMMENTED", "TRIAGED", "ASSIGNED", "UNASSIGNED"

    @Column(name = "field", length = 40)
    private String field; // Campo alterado (ex.: "priority", "assigned_to")

    @Column(name = "from_value", length = 100)
    private String fromValue; // Valor anterior

    @Column(name = "to_value", length = 100)
    private String toValue; // Novo valor

    @Column(name = "note", columnDefinition = "TEXT")
    private String note; // Comentário ou justificativa da transição

    @Column(name = "actor_id")
    private UUID actorId; // Usuário que realizou a ação

    @Column(name = "actor_email")
    private String actorEmail; // Email do ator (snapshot)

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    // Construtor, getters e setters
    public ServiceOrderHistory() {}

    public ServiceOrderHistory(ServiceOrder order, String eventType, String field,
                               String fromValue, String toValue, String note,
                               UUID actorId, String actorEmail) {
        this.serviceOrder = order;
        this.eventType = eventType;
        this.field = field;
        this.fromValue = fromValue;
        this.toValue = toValue;
        this.note = note;
        this.actorId = actorId;
        this.actorEmail = actorEmail;
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public ServiceOrder getServiceOrder() { return serviceOrder; }
    public void setServiceOrder(ServiceOrder serviceOrder) { this.serviceOrder = serviceOrder; }

    public String getEventType() { return eventType; }
    public void setEventType(String eventType) { this.eventType = eventType; }

    public String getField() { return field; }
    public void setField(String field) { this.field = field; }

    public String getFromValue() { return fromValue; }
    public void setFromValue(String fromValue) { this.fromValue = fromValue; }

    public String getToValue() { return toValue; }
    public void setToValue(String toValue) { this.toValue = toValue; }

    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }

    public UUID getActorId() { return actorId; }
    public void setActorId(UUID actorId) { this.actorId = actorId; }

    public String getActorEmail() { return actorEmail; }
    public void setActorEmail(String actorEmail) { this.actorEmail = actorEmail; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ServiceOrderHistory that = (ServiceOrderHistory) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}