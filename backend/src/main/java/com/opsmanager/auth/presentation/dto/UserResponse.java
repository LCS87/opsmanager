package com.opsmanager.auth.presentation.dto;

import com.opsmanager.auth.application.query.UserSummary;
import java.util.UUID;

/** Usuário nas respostas de autenticação. */
public record UserResponse(UUID id, String name, String email) {

    public static UserResponse from(UserSummary summary) {
        return new UserResponse(summary.id(), summary.name(), summary.email());
    }
}
