package com.opsmanager.organizations.presentation.dto;

import jakarta.validation.constraints.Size;

/** Payload de PATCH /organization (campos nulos não são alterados). */
public record UpdateOrganizationRequest(
        @Size(max = 120, message = "deve ter no máximo 120 caracteres") String name,
        @Size(max = 20, message = "deve ter no máximo 20 caracteres") String document,
        @Size(max = 64, message = "deve ter no máximo 64 caracteres") String timezone) {}
