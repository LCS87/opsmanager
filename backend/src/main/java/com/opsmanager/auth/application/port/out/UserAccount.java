package com.opsmanager.auth.application.port.out;

import java.util.UUID;

/** Snapshot da identidade global usado pelo módulo auth. */
public record UserAccount(UUID id, String name, String email, String passwordHash, boolean active) {

    public boolean isActive() {
        return active;
    }
}
