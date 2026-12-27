package com.opsmanager.audit.domain.model;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** Registro imutável de auditoria. O organization_id é nulo apenas em eventos sem tenant. */
public final class AuditLog {

    private final Long id;
    private final UUID organizationId;
    private final UUID actorId;
    private final String actorEmail;
    private final String action;
    private final String entityType;
    private final String entityId;
    private final String summary;
    private final Map<String, Object> beforeState;
    private final Map<String, Object> afterState;
    private final String ipAddress;
    private final String userAgent;
    private final String correlationId;
    private final Instant occurredAt;

    private AuditLog(
            Long id,
            UUID organizationId,
            UUID actorId,
            String actorEmail,
            String action,
            String entityType,
            String entityId,
            String summary,
            Map<String, Object> beforeState,
            Map<String, Object> afterState,
            String ipAddress,
            String userAgent,
            String correlationId,
            Instant occurredAt) {
        this.id = id;
        this.organizationId = organizationId;
        this.actorId = actorId;
        this.actorEmail = truncate(actorEmail, 160);
        this.action = requireText(action, "action", 60);
        this.entityType = requireText(entityType, "entityType", 60);
        this.entityId = truncate(entityId, 64);
        this.summary = truncate(summary, 255);
        this.beforeState = AuditSanitizer.sanitize(beforeState);
        this.afterState = AuditSanitizer.sanitize(afterState);
        this.ipAddress = truncate(ipAddress, 45);
        this.userAgent = truncate(userAgent, 300);
        this.correlationId = truncate(correlationId, 64);
        this.occurredAt = Objects.requireNonNull(occurredAt, "occurredAt must not be null");
    }

    public static AuditLog record(
            UUID organizationId,
            UUID actorId,
            String actorEmail,
            String action,
            String entityType,
            String entityId,
            String summary,
            Map<String, Object> beforeState,
            Map<String, Object> afterState,
            String ipAddress,
            String userAgent,
            String correlationId,
            Instant occurredAt) {
        return new AuditLog(
                null,
                organizationId,
                actorId,
                actorEmail,
                action,
                entityType,
                entityId,
                summary,
                beforeState,
                afterState,
                ipAddress,
                userAgent,
                correlationId,
                occurredAt);
    }

    public static AuditLog reconstitute(
            Long id,
            UUID organizationId,
            UUID actorId,
            String actorEmail,
            String action,
            String entityType,
            String entityId,
            String summary,
            Map<String, Object> beforeState,
            Map<String, Object> afterState,
            String ipAddress,
            String userAgent,
            String correlationId,
            Instant occurredAt) {
        return new AuditLog(
                Objects.requireNonNull(id, "id must not be null"),
                organizationId,
                actorId,
                actorEmail,
                action,
                entityType,
                entityId,
                summary,
                beforeState,
                afterState,
                ipAddress,
                userAgent,
                correlationId,
                occurredAt);
    }

    private static String requireText(String value, String field, int maxLength) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " é obrigatório.");
        }
        return truncate(value, maxLength);
    }

    private static String truncate(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        return value.length() > maxLength ? value.substring(0, maxLength) : value;
    }

    public Long id() {
        return id;
    }

    public UUID organizationId() {
        return organizationId;
    }

    public UUID actorId() {
        return actorId;
    }

    public String actorEmail() {
        return actorEmail;
    }

    public String action() {
        return action;
    }

    public String entityType() {
        return entityType;
    }

    public String entityId() {
        return entityId;
    }

    public String summary() {
        return summary;
    }

    public Map<String, Object> beforeState() {
        return beforeState;
    }

    public Map<String, Object> afterState() {
        return afterState;
    }

    public String ipAddress() {
        return ipAddress;
    }

    public String userAgent() {
        return userAgent;
    }

    public String correlationId() {
        return correlationId;
    }

    public Instant occurredAt() {
        return occurredAt;
    }
}
