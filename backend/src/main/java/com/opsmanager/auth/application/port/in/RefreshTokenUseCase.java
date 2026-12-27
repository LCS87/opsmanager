package com.opsmanager.auth.application.port.in;

import com.opsmanager.auth.application.query.RefreshResult;

/** Renovação de tokens com rotação e detecção de reuso do refresh token. */
public interface RefreshTokenUseCase {

    RefreshResult refresh(String refreshToken);
}
