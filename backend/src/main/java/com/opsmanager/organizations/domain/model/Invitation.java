package com.opsmanager.organizations.domain.model;

import com.opsmanager.shared.domain.AggregateRoot;
import com.opsmanager.shared.domain.Uuids;
import com.opsmanager.shared.domain.security.Role;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/** Convite de entrada em uma organização, com token de uso único armazenado apenas como hash. */
public final class Invitation extends AggregateRoot<UUID> {

    public static final Duration DEFAULT_TTL = Duration.ofHours(72);
    public static final int MAX_EMAIL_LENGTH = 160;

    private final UUID id;
    private final UUID organizationId;
    private final String email;
    private final Role role;
    private final UUID departmentId;
    private final String tokenHash;
    private final UUID invitedBy;
    private final Instant expiresAt;
    private Instant acceptedAt;
    private Instant revokedAt;
    private final Instant createdAt;
    private Instant updatedAt;

    private Invitation(
            UUID id,
            UUID organizationId,
            String email,
            Role role,
            UUID departmentId,
            String tokenHash,
            UUID invitedBy,
            Instant expiresAt,
            Instant acceptedAt,
            Instant revokedAt,
            Instant createdAt,
            Instant updatedAt) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.organizationId =
                Objects.requireNonNull(organizationId, "organizationId must not be null");
        this.email = requireValidEmail(email);
        this.role = requireInvitableRole(role);
        this.departmentId = departmentId;
        this.tokenHash = Objects.requireNonNull(tokenHash, "tokenHash must not be null");
        this.invitedBy = Objects.requireNonNull(invitedBy, "invitedBy must not be null");
        this.expiresAt = Objects.requireNonNull(expiresAt, "expiresAt must not be null");
        this.acceptedAt = acceptedAt;
        this.revokedAt = revokedAt;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt must not be null");
    }

    public static Invitation create(
            UUID organizationId,
            String email,
            Role role,
            UUID departmentId,
            String tokenHash,
            UUID invitedBy,
            Instant now,
            Duration ttl) {
        Objects.requireNonNull(now, "now must not be null");
        Objects.requireNonNull(ttl, "ttl must not be null");
        if (ttl.isZero() || ttl.isNegative()) {
            throw new IllegalArgumentException("Validade do convite deve ser positiva.");
        }
        return new Invitation(
                Uuids.timeOrdered(),
                organizationId,
                email,
                role,
                departmentId,
                tokenHash,
                invitedBy,
                now.plus(ttl),
                null,
                null,
                now,
                now);
    }

    public static Invitation reconstitute(
            UUID id,
            UUID organizationId,
            String email,
            Role role,
            UUID departmentId,
            String tokenHash,
            UUID invitedBy,
            Instant expiresAt,
            Instant acceptedAt,
            Instant revokedAt,
            Instant createdAt,
            Instant updatedAt) {
        return new Invitation(
                id,
                organizationId,
                email,
                role,
                departmentId,
                tokenHash,
                invitedBy,
                expiresAt,
                acceptedAt,
                revokedAt,
                createdAt,
                updatedAt);
    }

    public InvitationStatus status(Instant now) {
        if (acceptedAt != null) {
            return InvitationStatus.ACCEPTED;
        }
        if (revokedAt != null) {
            return InvitationStatus.REVOKED;
        }
        return expiresAt.isAfter(now) ? InvitationStatus.PENDING : InvitationStatus.EXPIRED;
    }

    public boolean isPending(Instant now) {
        return status(now) == InvitationStatus.PENDING;
    }

    public void accept(Instant now) {
        Objects.requireNonNull(now, "now must not be null");
        if (!isPending(now)) {
            throw new IllegalStateException("Convite não está pendente.");
        }
        this.acceptedAt = now;
        this.updatedAt = now;
    }

    public void revoke(Instant now) {
        Objects.requireNonNull(now, "now must not be null");
        if (!isPending(now)) {
            throw new IllegalStateException("Convite não está pendente.");
        }
        this.revokedAt = now;
        this.updatedAt = now;
    }

    private static String requireValidEmail(String value) {
        if (value == null || value.isBlank() || !value.contains("@")) {
            throw new IllegalArgumentException("E-mail do convite inválido.");
        }
        String trimmed = value.trim().toLowerCase(Locale.ROOT);
        if (trimmed.length() > MAX_EMAIL_LENGTH) {
            throw new IllegalArgumentException("E-mail do convite é muito longo.");
        }
        return trimmed;
    }

    private static Role requireInvitableRole(Role role) {
        Objects.requireNonNull(role, "role must not be null");
        if (role == Role.ORG_ADMIN) {
            throw new IllegalArgumentException("Convites não podem atribuir o papel ORG_ADMIN.");
        }
        return role;
    }

    @Override
    public UUID id() {
        return id;
    }

    public UUID organizationId() {
        return organizationId;
    }

    public String email() {
        return email;
    }

    public Role role() {
        return role;
    }

    public UUID departmentId() {
        return departmentId;
    }

    public String tokenHash() {
        return tokenHash;
    }

    public UUID invitedBy() {
        return invitedBy;
    }

    public Instant expiresAt() {
        return expiresAt;
    }

    public Instant acceptedAt() {
        return acceptedAt;
    }

    public Instant revokedAt() {
        return revokedAt;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public Instant updatedAt() {
        return updatedAt;
    }
}
