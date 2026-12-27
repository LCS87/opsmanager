package com.opsmanager.organizations.application.port.out;

import java.util.UUID;

/** Snapshot mínimo de um usuário global usado pelo módulo organizations. */
public record UserInfo(UUID id, String name, String email) {}
