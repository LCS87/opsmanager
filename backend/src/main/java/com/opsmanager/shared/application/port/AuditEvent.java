package com.opsmanager.shared.application.port;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Evento de auditoria publicado pelos módulos e persistido pelo módulo {@code audit} na mesma
 * transação (ou em transação própria, quando o evento precisa sobreviver a uma falha).
 *
 * <p>{@code beforeState}/{@code afterState} devem conter apenas campos allowlistados e nunca
 * segredos (senhas, tokens); o módulo de auditoria aplica sanitização adicional.
 */
public record AuditEvent(
        UUID organizationId,
        UUID actorId,
        String actorEmail,
        String action,
        String entityType,
        String entityId,
        String summary,
        Map<String, Object> beforeState,
        Map<String, Object> afterState) {

    public AuditEvent {
        Objects.requireNonNull(action, "action must not be null");
        Objects.requireNonNull(entityType, "entityType must not be null");
        beforeState = immutableCopy(beforeState);
        afterState = immutableCopy(afterState);
    }

    public static AuditEvent of(
            UUID organizationId,
            UUID actorId,
            String actorEmail,
            String action,
            String entityType,
            String entityId,
            String summary) {
        return new AuditEvent(
                organizationId,
                actorId,
                actorEmail,
                action,
                entityType,
                entityId,
                summary,
                null,
                null);
    }

    public AuditEvent withStates(Map<String, Object> before, Map<String, Object> after) {
        return new AuditEvent(
                organizationId,
                actorId,
                actorEmail,
                action,
                entityType,
                entityId,
                summary,
                before,
                after);
    }

    private static Map<String, Object> immutableCopy(Map<String, Object> source) {
        if (source == null) {
            return null;
        }
        return Collections.unmodifiableMap(new LinkedHashMap<>(source));
    }
}
