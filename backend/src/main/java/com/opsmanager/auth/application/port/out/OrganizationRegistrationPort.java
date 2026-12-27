package com.opsmanager.auth.application.port.out;

import java.util.UUID;

/**
 * Porta de saída do auth para o registro transacional de uma nova organização com primeiro
 * administrador: organização (slug único), membership ORG_ADMIN e as 4 políticas de SLA padrão
 * (implementada em {@code organizations.infrastructure}).
 */
public interface OrganizationRegistrationPort {

    RegisteredOrganization register(
            String organizationName, String document, UUID adminUserId, String adminEmail);
}
