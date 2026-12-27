package com.opsmanager.auth.presentation.dto;

import com.opsmanager.auth.application.query.RefreshResult;

/** Resposta da rotação de refresh token. */
public record RefreshResponse(String accessToken, String refreshToken, long expiresIn) {

    public static RefreshResponse from(RefreshResult result) {
        return new RefreshResponse(result.accessToken(), result.refreshToken(), result.expiresIn());
    }
}
