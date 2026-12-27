package com.opsmanager.organizations.presentation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Payload de POST /departments. */
public record CreateDepartmentRequest(
        @NotBlank(message = "é obrigatório")
                @Size(max = 100, message = "deve ter no máximo 100 caracteres")
                String name) {}
