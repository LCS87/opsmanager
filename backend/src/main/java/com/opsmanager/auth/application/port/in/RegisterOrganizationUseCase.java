package com.opsmanager.auth.application.port.in;

import com.opsmanager.auth.application.command.RegisterOrganizationCommand;
import com.opsmanager.auth.application.query.AuthResult;

/** Cadastro público de organização e primeiro administrador. */
public interface RegisterOrganizationUseCase {

    AuthResult register(RegisterOrganizationCommand command);
}
