package com.opsmanager.auth.presentation.dto;

import jakarta.validation.constraints.NotBlank;

/** Payload de POST /auth/refresh. */
public record RefreshRequest(@NotBlank(message = "é obrigatório") String refreshToken) {}
