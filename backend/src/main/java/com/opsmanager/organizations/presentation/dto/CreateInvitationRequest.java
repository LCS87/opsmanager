package com.opsmanager.organizations.presentation.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/** Payload de POST /invitations. */
public record CreateInvitationRequest(
        @NotBlank(message = "é obrigatório")
                @Email(message = "deve ser um e-mail válido")
                @Size(max = 160, message = "deve ter no máximo 160 caracteres")
                String email,
        @NotBlank(message = "é obrigatório")
                @Pattern(
                        regexp = "MANAGER|AGENT|REQUESTER|AUDITOR",
                        message = "deve ser MANAGER, AGENT, REQUESTER ou AUDITOR")
                String role,
        UUID departmentId) {}
