package com.opsmanager.shared.domain.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Matriz RBAC (docs/05, seção 3): cada papel tem exatamente as permissões documentadas. */
class RoleTest {

    @Test
    void orgAdminPossuiTodasAsPermissoes() {
        assertThat(Role.ORG_ADMIN.permissions()).containsExactlyInAnyOrder(Permission.values());
        for (Permission permission : Permission.values()) {
            assertThat(Role.ORG_ADMIN.has(permission)).isTrue();
        }
    }

    @Test
    void managerGerenciaAtivosEOrdensMasNaoConfiguracoesMembrosConvitesOuAuditoria() {
        assertThat(Role.MANAGER.permissions())
                .containsExactlyInAnyOrder(
                        Permission.ASSETS_READ,
                        Permission.ASSETS_WRITE,
                        Permission.ASSETS_RETIRE,
                        Permission.ORDERS_READ_ALL,
                        Permission.ORDERS_READ_OWN,
                        Permission.ORDERS_CREATE,
                        Permission.ORDERS_TRIAGE,
                        Permission.ORDERS_ASSIGN,
                        Permission.ORDERS_WORK,
                        Permission.ORDERS_CANCEL,
                        Permission.ORDERS_CLOSE,
                        Permission.COMMENTS_INTERNAL,
                        Permission.DASHBOARDS_READ,
                        Permission.REPORTS_EXPORT);
        assertThat(Role.MANAGER.has(Permission.ORG_SETTINGS_WRITE)).isFalse();
        assertThat(Role.MANAGER.has(Permission.MEMBERS_MANAGE)).isFalse();
        assertThat(Role.MANAGER.has(Permission.DEPARTMENTS_MANAGE)).isFalse();
        assertThat(Role.MANAGER.has(Permission.INVITATIONS_MANAGE)).isFalse();
        assertThat(Role.MANAGER.has(Permission.AUDIT_READ)).isFalse();
    }

    @Test
    void agentExecutaOrdensSemTriageAtribuicaoCancelamentoOuFechamento() {
        assertThat(Role.AGENT.permissions())
                .containsExactlyInAnyOrder(
                        Permission.ASSETS_READ,
                        Permission.ASSETS_WRITE,
                        Permission.ORDERS_READ_OWN,
                        Permission.ORDERS_CREATE,
                        Permission.ORDERS_WORK,
                        Permission.COMMENTS_INTERNAL,
                        Permission.DASHBOARDS_READ);
        assertThat(Role.AGENT.has(Permission.ORDERS_TRIAGE)).isFalse();
        assertThat(Role.AGENT.has(Permission.ORDERS_ASSIGN)).isFalse();
        assertThat(Role.AGENT.has(Permission.ORDERS_CANCEL)).isFalse();
        assertThat(Role.AGENT.has(Permission.ORDERS_CLOSE)).isFalse();
        assertThat(Role.AGENT.has(Permission.ORDERS_READ_ALL)).isFalse();
    }

    @Test
    void requesterAbreECancelaApenasAsPropriasOrdens() {
        assertThat(Role.REQUESTER.permissions())
                .containsExactlyInAnyOrder(
                        Permission.ORDERS_READ_OWN,
                        Permission.ORDERS_CREATE,
                        Permission.ORDERS_CANCEL,
                        Permission.ORDERS_CLOSE);
        assertThat(Role.REQUESTER.has(Permission.ORDERS_READ_ALL)).isFalse();
        assertThat(Role.REQUESTER.has(Permission.ASSETS_READ)).isFalse();
    }

    @Test
    void auditorLeDadosEAuditoriaSemEscrita() {
        assertThat(Role.AUDITOR.permissions())
                .containsExactlyInAnyOrder(
                        Permission.ASSETS_READ,
                        Permission.ORDERS_READ_ALL,
                        Permission.ORDERS_READ_OWN,
                        Permission.DASHBOARDS_READ,
                        Permission.REPORTS_EXPORT,
                        Permission.AUDIT_READ);
        assertThat(Role.AUDITOR.has(Permission.ASSETS_WRITE)).isFalse();
        assertThat(Role.AUDITOR.has(Permission.ORDERS_WORK)).isFalse();
        assertThat(Role.AUDITOR.has(Permission.ORG_SETTINGS_WRITE)).isFalse();
    }

    @Test
    void authorityDePapelUsaPrefixoRole() {
        assertThat(Role.ORG_ADMIN.authority()).isEqualTo("ROLE_ORG_ADMIN");
        assertThat(Role.MANAGER.authority()).isEqualTo("ROLE_MANAGER");
        assertThat(Role.AGENT.authority()).isEqualTo("ROLE_AGENT");
        assertThat(Role.REQUESTER.authority()).isEqualTo("ROLE_REQUESTER");
        assertThat(Role.AUDITOR.authority()).isEqualTo("ROLE_AUDITOR");
    }

    @Test
    void permissoesDeCadaPapelSaoImutaveis() {
        for (Role role : Role.values()) {
            assertThatThrownBy(() -> role.permissions().add(Permission.AUDIT_READ))
                    .isInstanceOf(UnsupportedOperationException.class);
        }
    }

    @ParameterizedTest
    @EnumSource(Permission.class)
    void authorityDaPermissaoSeguePadraoRecursoAcao(Permission permission) {
        assertThat(permission.authority()).isNotBlank().contains(":").doesNotContain(" ");
    }
}
