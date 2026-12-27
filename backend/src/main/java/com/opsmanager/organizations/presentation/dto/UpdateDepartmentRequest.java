package com.opsmanager.organizations.presentation.dto;

import jakarta.validation.constraints.Size;

/** Payload de PATCH /departments/{id} (renomear e/ou ativar/desativar). */
public record UpdateDepartmentRequest(
        @Size(max = 100, message = "deve ter no máximo 100 caracteres") String name,
        Boolean active) {}
