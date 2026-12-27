package com.opsmanager.shared.application.port;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Contrato do evento de auditoria publicado pelos módulos. */
class AuditEventTest {

    private static final UUID ORG_ID = UUID.randomUUID();
    private static final UUID ACTOR_ID = UUID.randomUUID();

    @Test
    void factoryOfCriaEventoSemEstados() {
        AuditEvent event =
                AuditEvent.of(
                        ORG_ID,
                        ACTOR_ID,
                        "ator@example.com",
                        AuditActions.USER_REGISTERED,
                        "User",
                        "id-1",
                        "Resumo");

        assertThat(event.organizationId()).isEqualTo(ORG_ID);
        assertThat(event.actorId()).isEqualTo(ACTOR_ID);
        assertThat(event.actorEmail()).isEqualTo("ator@example.com");
        assertThat(event.action()).isEqualTo(AuditActions.USER_REGISTERED);
        assertThat(event.entityType()).isEqualTo("User");
        assertThat(event.entityId()).isEqualTo("id-1");
        assertThat(event.summary()).isEqualTo("Resumo");
        assertThat(event.beforeState()).isNull();
        assertThat(event.afterState()).isNull();
    }

    @Test
    void withStatesCopiaEstadosEOsTornaImutaveis() {
        Map<String, Object> before = new HashMap<>();
        before.put("name", "Antes");
        Map<String, Object> after = new HashMap<>();
        after.put("name", "Depois");

        AuditEvent event =
                AuditEvent.of(
                                ORG_ID,
                                ACTOR_ID,
                                "ator@example.com",
                                "ACTION",
                                "Entity",
                                "id",
                                "Resumo")
                        .withStates(before, after);
        before.put("name", "Mutado");
        after.put("extra", "Mutado");

        assertThat(event.beforeState()).containsExactly(Map.entry("name", "Antes"));
        assertThat(event.afterState()).containsExactly(Map.entry("name", "Depois"));
        assertThatThrownBy(() -> event.beforeState().put("x", "y"))
                .isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> event.afterState().put("x", "y"))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void withStatesAceitaEstadosNulos() {
        AuditEvent event =
                AuditEvent.of(
                                ORG_ID,
                                ACTOR_ID,
                                "ator@example.com",
                                "ACTION",
                                "Entity",
                                "id",
                                "Resumo")
                        .withStates(null, null);

        assertThat(event.beforeState()).isNull();
        assertThat(event.afterState()).isNull();
    }

    @Test
    void exigeActionEEntityType() {
        assertThatThrownBy(() ->
                        AuditEvent.of(ORG_ID, ACTOR_ID, "a@b.com", null, "User", "1", "Resumo"))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("action");
        assertThatThrownBy(() ->
                        AuditEvent.of(ORG_ID, ACTOR_ID, "a@b.com", "ACTION", null, "1", "Resumo"))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("entityType");
    }
}
