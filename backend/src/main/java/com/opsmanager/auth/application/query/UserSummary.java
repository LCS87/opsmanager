package com.opsmanager.auth.application.query;

import java.util.UUID;

/** Identificação básica do usuário nas respostas de autenticação. */
public record UserSummary(UUID id, String name, String email) {}
