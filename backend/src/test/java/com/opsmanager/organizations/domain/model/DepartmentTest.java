package com.opsmanager.organizations.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Ciclo de vida e validações de departamento. */
class DepartmentTest {

    private static final Instant NOW = Instant.parse("2026-01-10T12:00:00Z");
    private static final UUID ORG_ID = UUID.randomUUID();

    @Test
    void createNormalizaNomeEIniciaAtivo() {
        Department department = Department.create(ORG_ID, "  Manutenção  ", NOW);

        assertThat(department.id()).isNotNull();
        assertThat(department.organizationId()).isEqualTo(ORG_ID);
        assertThat(department.name()).isEqualTo("Manutenção");
        assertThat(department.active()).isTrue();
        assertThat(department.createdAt()).isEqualTo(NOW);
        assertThat(department.updatedAt()).isEqualTo(NOW);
    }

    @Test
    void renameDesativarEAtivarAtualizamEstado() {
        Department department = Department.create(ORG_ID, "Manutenção", NOW);
        Instant t2 = NOW.plusSeconds(10);
        Instant t3 = NOW.plusSeconds(20);
        Instant t4 = NOW.plusSeconds(30);

        department.rename("  Predial  ", t2);
        assertThat(department.name()).isEqualTo("Predial");
        assertThat(department.updatedAt()).isEqualTo(t2);

        department.deactivate(t3);
        assertThat(department.active()).isFalse();
        assertThat(department.updatedAt()).isEqualTo(t3);

        department.activate(t4);
        assertThat(department.active()).isTrue();
        assertThat(department.updatedAt()).isEqualTo(t4);
    }

    @Test
    void rejeitaNomeInvalidoNaCriacaoERenomeacao() {
        assertThatThrownBy(() -> Department.create(ORG_ID, null, NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Nome do departamento é obrigatório.");
        assertThatThrownBy(() -> Department.create(ORG_ID, "   ", NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Department.create(ORG_ID, "d".repeat(101), NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("no máximo 100");

        Department department = Department.create(ORG_ID, "Predial", NOW);
        assertThatThrownBy(() -> department.rename(" ", NOW.plusSeconds(1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> department.rename("x".repeat(101), NOW.plusSeconds(1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(department.name()).isEqualTo("Predial");
    }

    @Test
    void exigeInstanteNaoNulo() {
        assertThatThrownBy(() -> Department.create(ORG_ID, "Predial", null))
                .isInstanceOf(NullPointerException.class);
        Department department = Department.create(ORG_ID, "Predial", NOW);
        assertThatThrownBy(() -> department.rename("Novo", null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> department.deactivate(null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> department.activate(null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void reconstitutePreservaEstadoInativo() {
        UUID id = UUID.randomUUID();
        Department department =
                Department.reconstitute(id, ORG_ID, "Predial", false, NOW, NOW.plusSeconds(5));

        assertThat(department.id()).isEqualTo(id);
        assertThat(department.name()).isEqualTo("Predial");
        assertThat(department.active()).isFalse();
        assertThat(department.createdAt()).isEqualTo(NOW);
        assertThat(department.updatedAt()).isEqualTo(NOW.plusSeconds(5));
    }
}
