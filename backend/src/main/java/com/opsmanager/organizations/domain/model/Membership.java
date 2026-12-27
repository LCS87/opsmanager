package com.opsmanager.organizations.domain.model;

import com.opsmanager.shared.domain.AggregateRoot;
import com.opsmanager.shared.domain.Uuids;
import com.opsmanager.shared.domain.security.Role;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Vínculo de um usuário com uma organização, com papel, departamento e status próprios. */
public final class Membership extends AggregateRoot<UUID> {

    private final UUID id;
    private final UUID organizationId;
    private final UUID userId;
    private UUID departmentId;
    private Role role;
    private MembershipStatus status;
    private final Instant createdAt;
    private Instant updatedAt;

    private Membership(
            UUID id,
            UUID organizationId,
            UUID userId,
            UUID departmentId,
            Role role,
            MembershipStatus status,
            Instant createdAt,
            Instant updatedAt) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.organizationId =
                Objects.requireNonNull(organizationId, "organizationId must not be null");
        this.userId = Objects.requireNonNull(userId, "userId must not be null");
        this.departmentId = departmentId;
        this.role = Objects.requireNonNull(role, "role must not be null");
        this.status = Objects.requireNonNull(status, "status must not be null");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt must not be null");
    }

    public static Membership create(
            UUID organizationId, UUID userId, UUID departmentId, Role role, Instant now) {
        Objects.requireNonNull(now, "now must not be null");
        return new Membership(
                Uuids.timeOrdered(),
                organizationId,
                userId,
                departmentId,
                role,
                MembershipStatus.ACTIVE,
                now,
                now);
    }

    public static Membership reconstitute(
            UUID id,
            UUID organizationId,
            UUID userId,
            UUID departmentId,
            Role role,
            MembershipStatus status,
            Instant createdAt,
            Instant updatedAt) {
        return new Membership(
                id, organizationId, userId, departmentId, role, status, createdAt, updatedAt);
    }

    public void changeRole(Role newRole, Instant now) {
        this.role = Objects.requireNonNull(newRole, "newRole must not be null");
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public void changeDepartment(UUID newDepartmentId, Instant now) {
        this.departmentId = newDepartmentId;
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public void disable(Instant now) {
        this.status = MembershipStatus.DISABLED;
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public void activate(Instant now) {
        this.status = MembershipStatus.ACTIVE;
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public boolean isActive() {
        return status == MembershipStatus.ACTIVE;
    }

    @Override
    public UUID id() {
        return id;
    }

    public UUID organizationId() {
        return organizationId;
    }

    public UUID userId() {
        return userId;
    }

    public UUID departmentId() {
        return departmentId;
    }

    public Role role() {
        return role;
    }

    public MembershipStatus status() {
        return status;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public Instant updatedAt() {
        return updatedAt;
    }
}
