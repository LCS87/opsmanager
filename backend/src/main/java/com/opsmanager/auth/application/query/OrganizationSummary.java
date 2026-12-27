package com.opsmanager.auth.application.query;

import java.util.UUID;

/** Organização ativa/disponível do usuário e papel nele exercido. */
public record OrganizationSummary(UUID id, String name, String slug, String role) {}
