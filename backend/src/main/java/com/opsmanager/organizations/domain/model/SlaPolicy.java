package com.opsmanager.organizations.domain.model;

import com.opsmanager.shared.domain.AggregateRoot;
import com.opsmanager.shared.domain.Uuids;
import com.opsmanager.shared.domain.model.Priority;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Política de SLA da organização para uma prioridade: tempos-alvo de resposta e resolução. */
public final class SlaPolicy extends AggregateRoot<UUID> {

    private final UUID id;
    private final UUID organizationId;
    private final Priority priority;
    private int responseMinutes;
    private int resolutionMinutes;
    private Instant updatedAt;
    private UUID updatedBy;

    private SlaPolicy(
            UUID id,
            UUID organizationId,
            Priority priority,
            int responseMinutes,
            int resolutionMinutes,
            Instant updatedAt,
            UUID updatedBy) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.organizationId =
                Objects.requireNonNull(organizationId, "organizationId must not be null");
        this.priority = Objects.requireNonNull(priority, "priority must not be null");
        validateTimes(responseMinutes, resolutionMinutes);
        this.responseMinutes = responseMinutes;
        this.resolutionMinutes = resolutionMinutes;
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt must not be null");
        this.updatedBy = updatedBy;
    }

    /** Políticas padrão criadas no registro da organização (docs/03, seção 4). */
    public static List<SlaPolicy> defaults(UUID organizationId, Instant now) {
        return List.of(
                create(organizationId, Priority.CRITICAL, 30, 240, now),
                create(organizationId, Priority.HIGH, 60, 480, now),
                create(organizationId, Priority.MEDIUM, 240, 1440, now),
                create(organizationId, Priority.LOW, 480, 2880, now));
    }

    public static SlaPolicy create(
            UUID organizationId,
            Priority priority,
            int responseMinutes,
            int resolutionMinutes,
            Instant now) {
        Objects.requireNonNull(now, "now must not be null");
        return new SlaPolicy(
                Uuids.timeOrdered(),
                organizationId,
                priority,
                responseMinutes,
                resolutionMinutes,
                now,
                null);
    }

    public static SlaPolicy reconstitute(
            UUID id,
            UUID organizationId,
            Priority priority,
            int responseMinutes,
            int resolutionMinutes,
            Instant updatedAt,
            UUID updatedBy) {
        return new SlaPolicy(
                id,
                organizationId,
                priority,
                responseMinutes,
                resolutionMinutes,
                updatedAt,
                updatedBy);
    }

    public void update(int newResponseMinutes, int newResolutionMinutes, UUID by, Instant now) {
        validateTimes(newResponseMinutes, newResolutionMinutes);
        this.responseMinutes = newResponseMinutes;
        this.resolutionMinutes = newResolutionMinutes;
        this.updatedBy = by;
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public static void validateTimes(int responseMinutes, int resolutionMinutes) {
        if (responseMinutes <= 0) {
            throw new IllegalArgumentException("Tempo de resposta deve ser maior que zero.");
        }
        if (resolutionMinutes <= 0) {
            throw new IllegalArgumentException("Tempo de resolução deve ser maior que zero.");
        }
        if (resolutionMinutes < responseMinutes) {
            throw new IllegalArgumentException(
                    "Tempo de resolução deve ser maior ou igual ao tempo de resposta.");
        }
    }

    @Override
    public UUID id() {
        return id;
    }

    public UUID organizationId() {
        return organizationId;
    }

    public Priority priority() {
        return priority;
    }

    public int responseMinutes() {
        return responseMinutes;
    }

    public int resolutionMinutes() {
        return resolutionMinutes;
    }

    public Instant updatedAt() {
        return updatedAt;
    }

    public UUID updatedBy() {
        return updatedBy;
    }
}
