package com.opsmanager.shared.infrastructure.persistence;

import com.opsmanager.shared.application.tenant.TenantContext;
import java.util.UUID;
import org.hibernate.context.spi.CurrentTenantIdentifierResolver;

/**
 * Liga o multi-tenancy discriminator do Hibernate ao {@link TenantContext}. Sessões sem ator
 * autenticado usam {@link TenantContext#ROOT_TENANT}, reconhecido como "root": os filtros
 * automáticos de {@code @TenantId} não são aplicados e os inserts preservam o {@code
 * organization_id} atribuído explicitamente pelo caso de uso.
 */
public class TenantIdentifierResolver implements CurrentTenantIdentifierResolver<UUID> {

    @Override
    public UUID resolveCurrentTenantIdentifier() {
        return TenantContext.tenantIdentifier();
    }

    @Override
    public boolean validateExistingCurrentSessions() {
        return false;
    }

    @Override
    public boolean isRoot(UUID tenantId) {
        return TenantContext.ROOT_TENANT.equals(tenantId);
    }
}
