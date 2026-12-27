package com.opsmanager.organizations.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Regras de organização: validações, slug único e atualização. */
class OrganizationTest {

    private static final Instant NOW = Instant.parse("2026-01-10T12:00:00Z");
    private static final Instant LATER = NOW.plusSeconds(3600);

    @Test
    void createAplicaDefaultsEValidaCampos() {
        Organization org = Organization.create("  Acme Ltda  ", null, null, "acme-ltda", NOW);

        assertThat(org.id()).isNotNull();
        assertThat(org.name()).isEqualTo("Acme Ltda");
        assertThat(org.slug()).isEqualTo("acme-ltda");
        assertThat(org.document()).isNull();
        assertThat(org.timezone()).isEqualTo(Organization.DEFAULT_TIMEZONE);
        assertThat(org.status()).isEqualTo(OrganizationStatus.ACTIVE);
        assertThat(org.createdAt()).isEqualTo(NOW);
        assertThat(org.updatedAt()).isEqualTo(NOW);
    }

    @Test
    void createComTimezoneEmBrancoUsaDefault() {
        Organization org = Organization.create("Acme", null, "   ", "acme", NOW);

        assertThat(org.timezone()).isEqualTo(Organization.DEFAULT_TIMEZONE);
    }

    @Test
    void createNormalizaDocumentoValido() {
        Organization comCnpj =
                Organization.create("Acme", "11.222.333/0001-81", "America/Sao_Paulo", "acme", NOW);
        Organization comCpf = Organization.create("Ana", "529.982.247-25", "UTC", "ana", NOW);

        assertThat(comCnpj.document()).isEqualTo("11222333000181");
        assertThat(comCpf.document()).isEqualTo("52998224725");
        assertThat(comCpf.timezone()).isEqualTo("UTC");
    }

    @Test
    void rejeitaNomeInvalido() {
        assertThatThrownBy(() -> Organization.create(null, null, null, "acme", NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Nome da organização é obrigatório.");
        assertThatThrownBy(() -> Organization.create("   ", null, null, "acme", NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Nome da organização é obrigatório.");
        assertThatThrownBy(() -> Organization.create("x".repeat(121), null, null, "acme", NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("no máximo 120");
    }

    @Test
    void rejeitaSlugInvalido() {
        assertThatThrownBy(() -> Organization.create("Acme", null, null, null, NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Slug da organização é obrigatório.");
        assertThatThrownBy(() -> Organization.create("Acme", null, null, "   ", NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Slug da organização é obrigatório.");
        assertThatThrownBy(() -> Organization.create("Acme", null, null, "s".repeat(141), NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Slug da organização é muito longo.");
    }

    @Test
    void rejeitaDocumentoInvalido() {
        assertThatThrownBy(() ->
                        Organization.create(
                                "Acme", "123.456.789-01", "America/Sao_Paulo", "acme", NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Documento inválido");
    }

    @Test
    void rejeitaTimezoneInvalido() {
        assertThatThrownBy(() -> Organization.create("Acme", null, "Marte/Phobos", "acme", NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Fuso horário inválido: Marte/Phobos.");
        assertThatCode(() -> Organization.create("Acme", null, "  ", "acme", NOW))
                .doesNotThrowAnyException();
        assertThatThrownBy(() ->
                        Organization.reconstitute(
                                UUID.randomUUID(),
                                "Acme",
                                "acme",
                                null,
                                null,
                                OrganizationStatus.ACTIVE,
                                NOW,
                                NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Fuso horário é obrigatório.");
    }

    @Test
    void updateAlteraNomeDocumentoETimezone() {
        Organization org =
                Organization.create("Acme", "11.222.333/0001-81", "America/Sao_Paulo", "acme", NOW);

        org.update("  Acme Renovada  ", "529.982.247-25", "UTC", LATER);

        assertThat(org.name()).isEqualTo("Acme Renovada");
        assertThat(org.document()).isEqualTo("52998224725");
        assertThat(org.timezone()).isEqualTo("UTC");
        assertThat(org.updatedAt()).isEqualTo(LATER);
        assertThat(org.slug()).isEqualTo("acme");

        org.update("Acme Renovada", null, "UTC", LATER.plusSeconds(1));
        assertThat(org.document()).isNull();
    }

    @Test
    void updateRejeitaNomeDocumentoOuTimezoneInvalidos() {
        Organization org = Organization.create("Acme", null, "UTC", "acme", NOW);

        assertThatThrownBy(() -> org.update(" ", null, "UTC", LATER))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> org.update("Acme", "123", "UTC", LATER))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> org.update("Acme", null, "Invalido/Zone", LATER))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> org.update("Acme", null, "UTC", null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void slugifyRemoveAcentosSimbolosERespeitaTamanhoMaximo() {
        assertThat(Organization.slugify(null)).isEqualTo("org");
        assertThat(Organization.slugify("   ")).isEqualTo("org");
        assertThat(Organization.slugify("---")).isEqualTo("org");
        assertThat(Organization.slugify("Ação & Cia. Ltda")).isEqualTo("acao-cia-ltda");
        assertThat(Organization.slugify("Café com Pão")).isEqualTo("cafe-com-pao");
        assertThat(Organization.slugify("x".repeat(200))).hasSize(Organization.MAX_SLUG_LENGTH);
    }

    @Test
    void uniqueSlugAcrescentaSufixoNumericoQuandoHaColisao() {
        Set<String> taken = Set.of("acme", "acme-2", "acme-3");

        assertThat(Organization.uniqueSlug("Acme", taken::contains)).isEqualTo("acme-4");
        assertThat(Organization.uniqueSlug("Acme", slug -> false)).isEqualTo("acme");
        assertThat(Organization.uniqueSlug("Acme", Set.of("acme")::contains)).isEqualTo("acme-2");
    }

    @Test
    void uniqueSlugTruncaBaseParaCaberComSufixoSemHifenFinal() {
        String base = "a".repeat(137) + "-" + "b".repeat(10);
        String slugifiedBase = Organization.slugify(base);
        String withCollision = Organization.uniqueSlug(base, Set.of(slugifiedBase)::contains);

        assertThat(slugifiedBase).hasSize(Organization.MAX_SLUG_LENGTH);
        assertThat(withCollision).isEqualTo("a".repeat(137) + "-2").hasSizeLessThanOrEqualTo(140);

        String longName = "x".repeat(200);
        String longCandidate = Organization.uniqueSlug(longName, Set.of("x".repeat(140))::contains);
        assertThat(longCandidate).hasSize(Organization.MAX_SLUG_LENGTH).endsWith("-2");
    }

    @Test
    void reconstitutePreservaEstado() {
        UUID id = UUID.randomUUID();
        Organization org =
                Organization.reconstitute(
                        id,
                        "Acme",
                        "acme",
                        "11222333000181",
                        "UTC",
                        OrganizationStatus.SUSPENDED,
                        NOW,
                        LATER);

        assertThat(org.id()).isEqualTo(id);
        assertThat(org.status()).isEqualTo(OrganizationStatus.SUSPENDED);
        assertThat(org.createdAt()).isEqualTo(NOW);
        assertThat(org.updatedAt()).isEqualTo(LATER);
    }
}
