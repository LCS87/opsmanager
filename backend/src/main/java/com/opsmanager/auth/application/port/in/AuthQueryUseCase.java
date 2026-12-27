package com.opsmanager.auth.application.port.in;

import com.opsmanager.auth.application.query.MeResult;
import com.opsmanager.shared.application.security.Actor;

/** Consulta do contexto do usuário autenticado (/auth/me). */
public interface AuthQueryUseCase {

    MeResult me(Actor actor);
}
