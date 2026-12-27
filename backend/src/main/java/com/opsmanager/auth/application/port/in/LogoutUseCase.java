package com.opsmanager.auth.application.port.in;

import com.opsmanager.shared.application.security.Actor;

/** Logout: revoga a família de refresh tokens do token informado. */
public interface LogoutUseCase {

    void logout(Actor actor, String refreshToken);
}
