package com.opsmanager.auth.application.port.in;

import com.opsmanager.auth.application.query.AuthResult;
import com.opsmanager.shared.application.security.Actor;
import java.util.UUID;

/** Troca da organização ativa emitindo novo par de tokens. */
public interface SwitchOrganizationUseCase {

    AuthResult switchOrganization(Actor actor, UUID organizationId);
}
