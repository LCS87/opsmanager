package com.opsmanager.auth.presentation.dto;

import jakarta.validation.constraints.NotBlank;

/** Payload de POST /auth/logout. */
public record LogoutRequest(@NotBlank(message = "é obrigatório") String refreshToken) {}
