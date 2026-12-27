package com.opsmanager.auth.presentation.dto;

import com.opsmanager.shared.presentation.validation.ValidPassword;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Payload de POST /auth/register. */
@Schema(description = "Cadastro de organização com primeiro administrador")
public record RegisterRequest(
        @NotBlank(message = "é obrigatório")
                @Size(max = 120, message = "deve ter no máximo 120 caracteres")
                @Schema(description = "Nome da organização", example = "Acme Ltda")
                String organizationName,
        @Size(max = 20, message = "deve ter no máximo 20 caracteres")
                @Schema(
                        description = "CPF ou CNPJ (com ou sem máscara)",
                        example = "11222333000181")
                String document,
        @NotBlank(message = "é obrigatório")
                @Size(max = 120, message = "deve ter no máximo 120 caracteres")
                @Schema(description = "Nome do primeiro administrador", example = "Ana Souza")
                String adminName,
        @NotBlank(message = "é obrigatório")
                @Email(message = "deve ser um e-mail válido")
                @Size(max = 160, message = "deve ter no máximo 160 caracteres")
                @Schema(
                        description = "E-mail do primeiro administrador",
                        example = "ana@empresa.com")
                String adminEmail,
        @NotBlank(message = "é obrigatório")
                @ValidPassword
                @Schema(description = "Senha forte", example = "SenhaForte!2026")
                String password) {}
