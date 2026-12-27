package com.opsmanager.audit.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Registro imutável de auditoria: obrigatoriedade, truncamento e sanitização. */
class AuditLogTest {

    private static final Instant NOW = Instant.parse("2026-01-10T12:00:00Z");
    private static final UUID ORG_ID = UUID.randomUUID();
    private static final UUID ACTOR_ID = UUID.randomUUID();

    @Test
    void recordPreservaCamposESanitizaEstados() {
        AuditLog log =
                AuditLog.record(
                        ORG_ID,
                        ACTOR_ID,
                        "ator@example.com",
                        "DEPARTMENT_UPDATED",
                        "Department",
                        "dep-1",
                        "Departamento atualizado.",
                        Map.of("name", "Antigo", "password", "nao-vaza"),
                        Map.of("name", "Novo", "refreshToken", "nao-vaza"),
                        "203.0.113.10",
                        "JUnit/5",
                        "corr-1",
                        NOW);

        assertThat(log.id()).isNull();
        assertThat(log.organizationId()).isEqualTo(ORG_ID);
        assertThat(log.actorId()).isEqualTo(ACTOR_ID);
        assertThat(log.actorEmail()).isEqualTo("ator@example.com");
        assertThat(log.action()).isEqualTo("DEPARTMENT_UPDATED");
        assertThat(log.entityType()).isEqualTo("Department");
        assertThat(log.entityId()).isEqualTo("dep-1");
        assertThat(log.summary()).isEqualTo("Departamento atualizado.");
        assertThat(log.beforeState()).containsExactly(Map.entry("name", "Antigo"));
        assertThat(log.afterState()).containsExactly(Map.entry("name", "Novo"));
        assertThat(log.ipAddress()).isEqualTo("203.0.113.10");
        assertThat(log.userAgent()).isEqualTo("JUnit/5");
        assertThat(log.correlationId()).isEqualTo("corr-1");
        assertThat(log.occurredAt()).isEqualTo(NOW);
    }

    @Test
    void recordAceitaCamposOpcionaisNulos() {
        AuditLog log =
                AuditLog.record(
                        null,
                        null,
                        null,
                        "LOGIN_FAILED",
                        "User",
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        NOW);

        assertThat(log.organizationId()).isNull();
        assertThat(log.actorId()).isNull();
        assertThat(log.actorEmail()).isNull();
        assertThat(log.entityId()).isNull();
        assertThat(log.summary()).isNull();
        assertThat(log.beforeState()).isNull();
        assertThat(log.afterState()).isNull();
        assertThat(log.ipAddress()).isNull();
        assertThat(log.userAgent()).isNull();
        assertThat(log.correlationId()).isNull();
        assertThat(log.occurredAt()).isEqualTo(NOW);
    }

    @Test
    void recordTruncaCamposAosLimitesDaColuna() {
        String actorEmail = "e".repeat(200);
        String entityId = "i".repeat(100);
        String summary = "s".repeat(300);
        String ipAddress = "1".repeat(60);
        String userAgent = "u".repeat(400);
        String correlationId = "c".repeat(100);

        AuditLog log =
                AuditLog.record(
                        ORG_ID,
                        ACTOR_ID,
                        actorEmail,
                        "ACTION",
                        "Entity",
                        entityId,
                        summary,
                        null,
                        null,
                        ipAddress,
                        userAgent,
                        correlationId,
                        NOW);

        assertThat(log.actorEmail()).hasSize(160).isEqualTo("e".repeat(160));
        assertThat(log.entityId()).hasSize(64).isEqualTo("i".repeat(64));
        assertThat(log.summary()).hasSize(255).isEqualTo("s".repeat(255));
        assertThat(log.ipAddress()).hasSize(45).isEqualTo("1".repeat(45));
        assertThat(log.userAgent()).hasSize(300).isEqualTo("u".repeat(300));
        assertThat(log.correlationId()).hasSize(64).isEqualTo("c".repeat(64));
    }

    @Test
    void recordExigeActionEntityTypeEOccurredAt() {
        assertThatThrownBy(() ->
                        AuditLog.record(
                                ORG_ID, ACTOR_ID, "a@b.com", null, "User", "1", "r", null, null,
                                null, null, null, NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("action é obrigatório.");
        assertThatThrownBy(() ->
                        AuditLog.record(
                                ORG_ID, ACTOR_ID, "a@b.com", "   ", "User", "1", "r", null, null,
                                null, null, null, NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() ->
                        AuditLog.record(
                                ORG_ID, ACTOR_ID, "a@b.com", "ACTION", null, "1", "r", null, null,
                                null, null, null, NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("entityType é obrigatório.");
        assertThatThrownBy(() ->
                        AuditLog.record(
                                ORG_ID, ACTOR_ID, "a@b.com", "ACTION", " ", "1", "r", null, null,
                                null, null, null, NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() ->
                        AuditLog.record(
                                ORG_ID, ACTOR_ID, "a@b.com", "ACTION", "User", "1", "r", null, null,
                                null, null, null, null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("occurredAt");
    }

    @Test
    void reconstituteExigeIdEPreservaCampos() {
        AuditLog log =
                AuditLog.reconstitute(
                        42L,
                        ORG_ID,
                        ACTOR_ID,
                        "ator@example.com",
                        "ACTION",
                        "Entity",
                        "entity-1",
                        "Resumo",
                        Map.of("campo", "antes"),
                        Map.of("campo", "depois"),
                        "127.0.0.1",
                        "Agent",
                        "corr",
                        NOW);

        assertThat(log.id()).isEqualTo(42L);
        assertThat(log.action()).isEqualTo("ACTION");
        assertThat(log.beforeState()).containsEntry("campo", "antes");
        assertThat(log.afterState()).containsEntry("campo", "depois");

        assertThatThrownBy(() ->
                        AuditLog.reconstitute(
                                null, ORG_ID, ACTOR_ID, "a@b.com", "ACTION", "Entity", "1", "r",
                                null, null, null, null, null, NOW))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("id");
    }

    @Test
    void truncamentoNaoAlteraValoresDentroDoLimite() {
        AuditLog log =
                AuditLog.record(
                        ORG_ID,
                        ACTOR_ID,
                        "curto@example.com",
                        "ACTION",
                        "Entity",
                        "id-curto",
                        "Resumo curto",
                        null,
                        null,
                        "10.0.0.1",
                        "UA",
                        "corr",
                        NOW);

        assertThat(log.actorEmail()).isEqualTo("curto@example.com");
        assertThat(log.entityId()).isEqualTo("id-curto");
        assertThat(log.summary()).isEqualTo("Resumo curto");
        assertThat(log.ipAddress()).isEqualTo("10.0.0.1");
        assertThat(log.userAgent()).isEqualTo("UA");
        assertThat(log.correlationId()).isEqualTo("corr");
    }
}
