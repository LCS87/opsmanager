package com.opsmanager.organizations.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.opsmanager.shared.domain.model.Priority;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Políticas de SLA padrão e regras de atualização. */
class SlaPolicyTest {

    private static final Instant NOW = Instant.parse("2026-01-10T12:00:00Z");
    private static final UUID ORG_ID = UUID.randomUUID();

    @Test
    void defaultsCriamAsQuatroPoliticasDocumentadas() {
        List<SlaPolicy> policies = SlaPolicy.defaults(ORG_ID, NOW);

        assertThat(policies)
                .extracting(
                        SlaPolicy::priority,
                        SlaPolicy::responseMinutes,
                        SlaPolicy::resolutionMinutes)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(Priority.CRITICAL, 30, 240),
                        org.assertj.core.groups.Tuple.tuple(Priority.HIGH, 60, 480),
                        org.assertj.core.groups.Tuple.tuple(Priority.MEDIUM, 240, 1440),
                        org.assertj.core.groups.Tuple.tuple(Priority.LOW, 480, 2880));
        assertThat(policies)
                .allSatisfy(policy -> {
                    assertThat(policy.id()).isNotNull();
                    assertThat(policy.organizationId()).isEqualTo(ORG_ID);
                    assertThat(policy.updatedAt()).isEqualTo(NOW);
                    assertThat(policy.updatedBy()).isNull();
                });
    }

    @Test
    void updateAlteraTemposERegistraResponsavel() {
        SlaPolicy policy = SlaPolicy.create(ORG_ID, Priority.HIGH, 60, 480, NOW);
        UUID by = UUID.randomUUID();
        Instant later = NOW.plusSeconds(60);

        policy.update(15, 120, by, later);

        assertThat(policy.responseMinutes()).isEqualTo(15);
        assertThat(policy.resolutionMinutes()).isEqualTo(120);
        assertThat(policy.updatedBy()).isEqualTo(by);
        assertThat(policy.updatedAt()).isEqualTo(later);
    }

    @Test
    void validateTimesRejeitaValoresNaoPositivosOuResolucaoMenorQueResposta() {
        assertThatCode(() -> SlaPolicy.validateTimes(10, 10)).doesNotThrowAnyException();
        assertThatThrownBy(() -> SlaPolicy.validateTimes(0, 10))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Tempo de resposta deve ser maior que zero.");
        assertThatThrownBy(() -> SlaPolicy.validateTimes(-1, 10))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> SlaPolicy.validateTimes(10, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Tempo de resolução deve ser maior que zero.");
        assertThatThrownBy(() -> SlaPolicy.validateTimes(120, 60))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Tempo de resolução deve ser maior ou igual ao tempo de resposta.");
    }

    @Test
    void createEUpdateRejeitamTemposInvalidosSemAlterarEstado() {
        assertThatThrownBy(() -> SlaPolicy.create(ORG_ID, Priority.LOW, 0, 10, NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> SlaPolicy.create(ORG_ID, Priority.LOW, 60, 10, NOW))
                .isInstanceOf(IllegalArgumentException.class);

        SlaPolicy policy = SlaPolicy.create(ORG_ID, Priority.LOW, 60, 120, NOW);
        assertThatThrownBy(() -> policy.update(200, 100, UUID.randomUUID(), NOW.plusSeconds(1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(policy.responseMinutes()).isEqualTo(60);
        assertThat(policy.resolutionMinutes()).isEqualTo(120);
        assertThat(policy.updatedBy()).isNull();
        assertThat(policy.updatedAt()).isEqualTo(NOW);
    }

    @Test
    void reconstitutePreservaEstadoEArgumentosObrigatoriosSaoValidados() {
        UUID id = UUID.randomUUID();
        UUID by = UUID.randomUUID();
        SlaPolicy policy =
                SlaPolicy.reconstitute(
                        id, ORG_ID, Priority.MEDIUM, 100, 200, NOW.plusSeconds(5), by);

        assertThat(policy.id()).isEqualTo(id);
        assertThat(policy.organizationId()).isEqualTo(ORG_ID);
        assertThat(policy.priority()).isEqualTo(Priority.MEDIUM);
        assertThat(policy.responseMinutes()).isEqualTo(100);
        assertThat(policy.resolutionMinutes()).isEqualTo(200);
        assertThat(policy.updatedAt()).isEqualTo(NOW.plusSeconds(5));
        assertThat(policy.updatedBy()).isEqualTo(by);

        assertThatThrownBy(() -> SlaPolicy.create(ORG_ID, Priority.LOW, 10, 20, null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> SlaPolicy.create(ORG_ID, null, 10, 20, NOW))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> policy.update(10, 20, by, null))
                .isInstanceOf(NullPointerException.class);
    }
}
