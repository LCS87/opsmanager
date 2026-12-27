package com.opsmanager.auth.application.port.out;

/** Access token emitido e sua validade em segundos. */
public record IssuedAccessToken(String token, long expiresInSeconds) {}
