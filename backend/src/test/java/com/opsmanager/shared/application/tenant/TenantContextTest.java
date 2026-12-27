package com.opsmanager.shared.application.tenant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.opsmanager.shared.application.security.Actor;
import com.opsmanager.shared.domain.security.Role;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** Contexto do tenant por thread lido pelo resolvedor do Hibernate. */
class TenantContextTest {

    private static final UUID USER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID ORG_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    void semAtorUsaTenantRootENaoPermiteRequire() {
        assertThat(TenantContext.current()).isEmpty();
        assertThat(TenantContext.organizationId()).isNull();
        assertThat(TenantContext.tenantIdentifier()).isEqualTo(TenantContext.ROOT_TENANT);
        assertThatThrownBy(TenantContext::require)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Nenhum ator autenticado");
    }

    @Test
    void comAtorExpoeOrganizacaoComoIdentificadorDoTenant() {
        Actor actor = new Actor(USER_ID, ORG_ID, Role.AGENT, "Agente", "agente@example.com");
        TenantContext.set(actor);

        assertThat(TenantContext.current()).contains(actor);
        assertThat(TenantContext.require()).isEqualTo(actor);
        assertThat(TenantContext.organizationId()).isEqualTo(ORG_ID);
        assertThat(TenantContext.tenantIdentifier()).isEqualTo(ORG_ID);
        assertThat(TenantContext.tenantIdentifier()).isNotEqualTo(TenantContext.ROOT_TENANT);
    }

    @Test
    void clearRemoveAtorDaThread() {
        TenantContext.set(
                new Actor(USER_ID, ORG_ID, Role.AUDITOR, "Auditor", "auditor@example.com"));
        TenantContext.clear();

        assertThat(TenantContext.current()).isEmpty();
        assertThat(TenantContext.organizationId()).isNull();
        assertThat(TenantContext.tenantIdentifier()).isEqualTo(TenantContext.ROOT_TENANT);
    }

    @Test
    void setNaoAceitaAtorNulo() {
        assertThatThrownBy(() -> TenantContext.set(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("actor");
    }
}
