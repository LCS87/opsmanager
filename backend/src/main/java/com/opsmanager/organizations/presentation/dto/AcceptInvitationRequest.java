package com.opsmanager.organizations.presentation.dto;

import jakarta.validation.constraints.Size;

/**
 * Payload de POST /invitations/{token}/accept. Nome e senha são obrigatórios apenas quando o e-mail
 * do convite ainda não possui usuário; a validação é feita no caso de uso.
 */
public record AcceptInvitationRequest(
        @Size(max = 120, message = "deve ter no máximo 120 caracteres") String name,
        @Size(max = 128, message = "deve ter no máximo 128 caracteres") String password) {}
