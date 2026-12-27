package com.opsmanager.users.presentation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Payload de PATCH /users/me. */
public record UpdateProfileRequest(
        @NotBlank(message = "é obrigatório")
                @Size(max = 120, message = "deve ter no máximo 120 caracteres")
                String name) {}
