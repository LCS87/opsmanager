package com.opsmanager.audit.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Entidade JPA de auditoria (append-only). Não usa {@code @TenantId} porque {@code organization_id}
 * é opcional (nulo em eventos sem tenant) e porque a filtragem é sempre explícita nas consultas da
 * aplicação.
 */
@Entity
@Table(name = "audit_logs")
class AuditLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "organization_id")
    private UUID organizationId;

    @Column(name = "actor_id")
    private UUID actorId;

    @Column(name = "actor_email", length = 160)
    private String actorEmail;

    @Column(nullable = false, length = 60)
    private String action;

    @Column(name = "entity_type", nullable = false, length = 60)
    private String entityType;

    @Column(name = "entity_id", length = 64)
    private String entityId;

    @Column(length = 255)
    private String summary;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "before_state", columnDefinition = "jsonb")
    private Map<String, Object> beforeState;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "after_state", columnDefinition = "jsonb")
    private Map<String, Object> afterState;

    @Column(name = "ip_address", length = 45)
    private String ipAddress;

    @Column(name = "user_agent", length = 300)
    private String userAgent;

    @Column(name = "correlation_id", length = 64)
    private String correlationId;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    protected AuditLogEntity() {}

    Long getId() {
        return id;
    }

    UUID getOrganizationId() {
        return organizationId;
    }

    void setOrganizationId(UUID organizationId) {
        this.organizationId = organizationId;
    }

    UUID getActorId() {
        return actorId;
    }

    void setActorId(UUID actorId) {
        this.actorId = actorId;
    }

    String getActorEmail() {
        return actorEmail;
    }

    void setActorEmail(String actorEmail) {
        this.actorEmail = actorEmail;
    }

    String getAction() {
        return action;
    }

    void setAction(String action) {
        this.action = action;
    }

    String getEntityType() {
        return entityType;
    }

    void setEntityType(String entityType) {
        this.entityType = entityType;
    }

    String getEntityId() {
        return entityId;
    }

    void setEntityId(String entityId) {
        this.entityId = entityId;
    }

    String getSummary() {
        return summary;
    }

    void setSummary(String summary) {
        this.summary = summary;
    }

    Map<String, Object> getBeforeState() {
        return beforeState;
    }

    void setBeforeState(Map<String, Object> beforeState) {
        this.beforeState = beforeState;
    }

    Map<String, Object> getAfterState() {
        return afterState;
    }

    void setAfterState(Map<String, Object> afterState) {
        this.afterState = afterState;
    }

    String getIpAddress() {
        return ipAddress;
    }

    void setIpAddress(String ipAddress) {
        this.ipAddress = ipAddress;
    }

    String getUserAgent() {
        return userAgent;
    }

    void setUserAgent(String userAgent) {
        this.userAgent = userAgent;
    }

    String getCorrelationId() {
        return correlationId;
    }

    void setCorrelationId(String correlationId) {
        this.correlationId = correlationId;
    }

    Instant getOccurredAt() {
        return occurredAt;
    }

    void setOccurredAt(Instant occurredAt) {
        this.occurredAt = occurredAt;
    }
}
