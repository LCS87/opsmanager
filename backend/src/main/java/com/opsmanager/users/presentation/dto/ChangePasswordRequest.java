package com.opsmanager.users.presentation.dto;

import com.opsmanager.shared.presentation.validation.ValidPassword;
import jakarta.validation.constraints.NotBlank;

/** Payload de POST /users/me/change-password. */
public record ChangePasswordRequest(
        @NotBlank(message = "é obrigatório") String currentPassword,
        @NotBlank(message = "é obrigatório") @ValidPassword String newPassword) {}
