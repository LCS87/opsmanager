package com.opsmanager.organizations.domain.model;

import com.opsmanager.shared.domain.AggregateRoot;
import com.opsmanager.shared.domain.Uuids;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Departamento da organização (agrupamento de membros e ativos). */
public final class Department extends AggregateRoot<UUID> {

    public static final int MAX_NAME_LENGTH = 100;

    private final UUID id;
    private final UUID organizationId;
    private String name;
    private boolean active;
    private final Instant createdAt;
    private Instant updatedAt;

    private Department(
            UUID id,
            UUID organizationId,
            String name,
            boolean active,
            Instant createdAt,
            Instant updatedAt) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.organizationId =
                Objects.requireNonNull(organizationId, "organizationId must not be null");
        this.name = requireValidName(name);
        this.active = active;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt must not be null");
    }

    public static Department create(UUID organizationId, String name, Instant now) {
        Objects.requireNonNull(now, "now must not be null");
        return new Department(Uuids.timeOrdered(), organizationId, name, true, now, now);
    }

    public static Department reconstitute(
            UUID id,
            UUID organizationId,
            String name,
            boolean active,
            Instant createdAt,
            Instant updatedAt) {
        return new Department(id, organizationId, name, active, createdAt, updatedAt);
    }

    public void rename(String newName, Instant now) {
        this.name = requireValidName(newName);
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public void deactivate(Instant now) {
        this.active = false;
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public void activate(Instant now) {
        this.active = true;
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    private static String requireValidName(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Nome do departamento é obrigatório.");
        }
        String trimmed = value.trim();
        if (trimmed.length() > MAX_NAME_LENGTH) {
            throw new IllegalArgumentException(
                    "Nome do departamento deve ter no máximo " + MAX_NAME_LENGTH + " caracteres.");
        }
        return trimmed;
    }

    @Override
    public UUID id() {
        return id;
    }

    public UUID organizationId() {
        return organizationId;
    }

    public String name() {
        return name;
    }

    public boolean active() {
        return active;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public Instant updatedAt() {
        return updatedAt;
    }
}
