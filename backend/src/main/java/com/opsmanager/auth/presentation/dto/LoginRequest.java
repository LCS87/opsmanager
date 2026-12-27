package com.opsmanager.auth.presentation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Payload de POST /auth/login. */
public record LoginRequest(
        @NotBlank(message = "é obrigatório")
                @Email(message = "deve ser um e-mail válido")
                @Size(max = 160, message = "deve ter no máximo 160 caracteres")
                @Schema(description = "E-mail cadastrado", example = "ana@empresa.com")
                String email,
        @NotBlank(message = "é obrigatório")
                @Schema(description = "Senha", example = "SenhaForte!2026")
                String password) {}
