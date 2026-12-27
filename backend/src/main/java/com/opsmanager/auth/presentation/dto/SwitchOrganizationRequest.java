package com.opsmanager.auth.presentation.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/** Payload de POST /auth/switch-organization. */
public record SwitchOrganizationRequest(@NotNull(message = "é obrigatório") UUID organizationId) {}
