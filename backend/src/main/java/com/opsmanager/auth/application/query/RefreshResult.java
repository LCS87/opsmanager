package com.opsmanager.auth.application.query;

/** Resultado da rotação do refresh token: novo par de tokens. */
public record RefreshResult(String accessToken, String refreshToken, long expiresIn) {}
