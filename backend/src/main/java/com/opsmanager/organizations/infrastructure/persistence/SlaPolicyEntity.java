package com.opsmanager.organizations.infrastructure.persistence;

import com.opsmanager.shared.domain.model.Priority;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.TenantId;

/** Entidade JPA de política de SLA, filtrada automaticamente por {@code @TenantId}. */
@Entity
@Table(name = "sla_policies")
class SlaPolicyEntity {

    @Id private UUID id;

    @TenantId
    @Column(name = "organization_id", nullable = false, updatable = false)
    private UUID organizationId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Priority priority;

    @Column(name = "response_minutes", nullable = false)
    private int responseMinutes;

    @Column(name = "resolution_minutes", nullable = false)
    private int resolutionMinutes;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "updated_by")
    private UUID updatedBy;

    @Version
    @Column(nullable = false)
    private long version;

    protected SlaPolicyEntity() {}

    SlaPolicyEntity(UUID id) {
        this.id = id;
    }

    UUID getId() {
        return id;
    }

    UUID getOrganizationId() {
        return organizationId;
    }

    void setOrganizationId(UUID organizationId) {
        this.organizationId = organizationId;
    }

    Priority getPriority() {
        return priority;
    }

    void setPriority(Priority priority) {
        this.priority = priority;
    }

    int getResponseMinutes() {
        return responseMinutes;
    }

    void setResponseMinutes(int responseMinutes) {
        this.responseMinutes = responseMinutes;
    }

    int getResolutionMinutes() {
        return resolutionMinutes;
    }

    void setResolutionMinutes(int resolutionMinutes) {
        this.resolutionMinutes = resolutionMinutes;
    }

    Instant getUpdatedAt() {
        return updatedAt;
    }

    void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    UUID getUpdatedBy() {
        return updatedBy;
    }

    void setUpdatedBy(UUID updatedBy) {
        this.updatedBy = updatedBy;
    }
}
