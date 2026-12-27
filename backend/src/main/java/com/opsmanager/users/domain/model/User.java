package com.opsmanager.users.domain.model;

import com.opsmanager.shared.domain.AggregateRoot;
import com.opsmanager.shared.domain.Uuids;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Identidade global de acesso (e-mail único), que pode ser membro de várias organizações. */
public final class User extends AggregateRoot<UUID> {

    public static final int MAX_NAME_LENGTH = 120;
    public static final int MAX_EMAIL_LENGTH = 160;

    private final UUID id;
    private String name;
    private final String email;
    private String passwordHash;
    private UserStatus status;
    private Instant lastLoginAt;
    private final Instant createdAt;
    private Instant updatedAt;

    private User(
            UUID id,
            String name,
            String email,
            String passwordHash,
            UserStatus status,
            Instant lastLoginAt,
            Instant createdAt,
            Instant updatedAt) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.name = requireValidName(name);
        this.email = requireValidEmail(email);
        this.passwordHash = Objects.requireNonNull(passwordHash, "passwordHash must not be null");
        this.status = Objects.requireNonNull(status, "status must not be null");
        this.lastLoginAt = lastLoginAt;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt must not be null");
    }

    public static User register(String name, String email, String passwordHash, Instant now) {
        Objects.requireNonNull(now, "now must not be null");
        return new User(
                Uuids.timeOrdered(), name, email, passwordHash, UserStatus.ACTIVE, null, now, now);
    }

    public static User reconstitute(
            UUID id,
            String name,
            String email,
            String passwordHash,
            UserStatus status,
            Instant lastLoginAt,
            Instant createdAt,
            Instant updatedAt) {
        return new User(id, name, email, passwordHash, status, lastLoginAt, createdAt, updatedAt);
    }

    public void updateName(String newName, Instant now) {
        this.name = requireValidName(newName);
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public void changePassword(String newPasswordHash, Instant now) {
        this.passwordHash =
                Objects.requireNonNull(newPasswordHash, "newPasswordHash must not be null");
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public void recordLogin(Instant now) {
        Objects.requireNonNull(now, "now must not be null");
        this.lastLoginAt = now;
        this.updatedAt = now;
    }

    public void disable(Instant now) {
        this.status = UserStatus.DISABLED;
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public void activate(Instant now) {
        this.status = UserStatus.ACTIVE;
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public boolean isActive() {
        return status == UserStatus.ACTIVE;
    }

    private static String requireValidName(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Nome é obrigatório.");
        }
        String trimmed = value.trim();
        if (trimmed.length() > MAX_NAME_LENGTH) {
            throw new IllegalArgumentException(
                    "Nome deve ter no máximo " + MAX_NAME_LENGTH + " caracteres.");
        }
        return trimmed;
    }

    private static String requireValidEmail(String value) {
        if (value == null || value.isBlank() || !value.contains("@")) {
            throw new IllegalArgumentException("E-mail inválido.");
        }
        String trimmed = value.trim();
        if (trimmed.length() > MAX_EMAIL_LENGTH) {
            throw new IllegalArgumentException("E-mail deve ter no máximo 160 caracteres.");
        }
        return trimmed;
    }

    @Override
    public UUID id() {
        return id;
    }

    public String name() {
        return name;
    }

    public String email() {
        return email;
    }

    public String passwordHash() {
        return passwordHash;
    }

    public UserStatus status() {
        return status;
    }

    public Instant lastLoginAt() {
        return lastLoginAt;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public Instant updatedAt() {
        return updatedAt;
    }
}
