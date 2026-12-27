package com.opsmanager.auth.application.port.in;

import com.opsmanager.auth.application.command.LoginCommand;
import com.opsmanager.auth.application.query.AuthResult;

/** Login com e-mail/senha, rate limit e emissão de tokens. */
public interface LoginUseCase {

    AuthResult login(LoginCommand command, String clientIp);
}
