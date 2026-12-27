package com.opsmanager.organizations.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.opsmanager.shared.domain.security.Role;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Regras de convite: criação, status derivado, aceite e revogação. */
class InvitationTest {

    private static final Instant NOW = Instant.parse("2026-01-10T12:00:00Z");
    private static final Instant LATER = NOW.plusSeconds(3600);
    private static final UUID ORG_ID = UUID.randomUUID();
    private static final UUID DEPT_ID = UUID.randomUUID();
    private static final UUID INVITED_BY = UUID.randomUUID();

    private static Invitation newInvitation() {
        return Invitation.create(
                ORG_ID,
                "  Novo@Example.COM ",
                Role.AGENT,
                DEPT_ID,
                "token-hash",
                INVITED_BY,
                NOW,
                Invitation.DEFAULT_TTL);
    }

    @Test
    void createNormalizaEmailECalculaExpiracao() {
        Invitation invitation = newInvitation();

        assertThat(invitation.id()).isNotNull();
        assertThat(invitation.organizationId()).isEqualTo(ORG_ID);
        assertThat(invitation.email()).isEqualTo("novo@example.com");
        assertThat(invitation.role()).isEqualTo(Role.AGENT);
        assertThat(invitation.departmentId()).isEqualTo(DEPT_ID);
        assertThat(invitation.tokenHash()).isEqualTo("token-hash");
        assertThat(invitation.invitedBy()).isEqualTo(INVITED_BY);
        assertThat(invitation.createdAt()).isEqualTo(NOW);
        assertThat(invitation.updatedAt()).isEqualTo(NOW);
        assertThat(invitation.expiresAt()).isEqualTo(NOW.plus(Duration.ofHours(72)));
        assertThat(invitation.acceptedAt()).isNull();
        assertThat(invitation.revokedAt()).isNull();
        assertThat(invitation.status(NOW)).isEqualTo(InvitationStatus.PENDING);
        assertThat(invitation.isPending(NOW)).isTrue();
    }

    @Test
    void statusDerivadoDistingueAceitoRevogadoPendenteEExpirado() {
        Invitation accepted = newInvitation();
        accepted.accept(NOW.plusSeconds(10));
        assertThat(accepted.status(NOW.plusSeconds(10))).isEqualTo(InvitationStatus.ACCEPTED);
        assertThat(accepted.status(NOW.plus(Duration.ofDays(30))))
                .isEqualTo(InvitationStatus.ACCEPTED);
        assertThat(accepted.isPending(NOW)).isFalse();

        Invitation revoked = newInvitation();
        revoked.revoke(NOW.plusSeconds(10));
        assertThat(revoked.status(NOW.plusSeconds(10))).isEqualTo(InvitationStatus.REVOKED);
        assertThat(revoked.status(NOW.plus(Duration.ofDays(30))))
                .isEqualTo(InvitationStatus.REVOKED);
        assertThat(revoked.isPending(NOW)).isFalse();

        Invitation pending = newInvitation();
        Instant justBeforeExpiry = pending.expiresAt().minusSeconds(1);
        assertThat(pending.status(justBeforeExpiry)).isEqualTo(InvitationStatus.PENDING);
        assertThat(pending.status(pending.expiresAt())).isEqualTo(InvitationStatus.EXPIRED);
        assertThat(pending.isPending(pending.expiresAt())).isFalse();
        assertThat(pending.status(pending.expiresAt().plusSeconds(1)))
                .isEqualTo(InvitationStatus.EXPIRED);
    }

    @Test
    void acceptERevokeAtualizamTimestampsEMudamStatus() {
        Invitation invitation = newInvitation();

        invitation.accept(LATER);

        assertThat(invitation.acceptedAt()).isEqualTo(LATER);
        assertThat(invitation.updatedAt()).isEqualTo(LATER);
        assertThat(invitation.status(LATER)).isEqualTo(InvitationStatus.ACCEPTED);

        Invitation other = newInvitation();
        other.revoke(LATER);
        assertThat(other.revokedAt()).isEqualTo(LATER);
        assertThat(other.updatedAt()).isEqualTo(LATER);
        assertThat(other.status(LATER)).isEqualTo(InvitationStatus.REVOKED);
    }

    @Test
    void acceptERevokeFalhamForaDoEstadoPendente() {
        Invitation accepted = newInvitation();
        accepted.accept(NOW.plusSeconds(1));
        assertThatThrownBy(() -> accepted.accept(NOW.plusSeconds(2)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Convite não está pendente.");
        assertThatThrownBy(() -> accepted.revoke(NOW.plusSeconds(2)))
                .isInstanceOf(IllegalStateException.class);

        Invitation revoked = newInvitation();
        revoked.revoke(NOW.plusSeconds(1));
        assertThatThrownBy(() -> revoked.revoke(NOW.plusSeconds(2)))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> revoked.accept(NOW.plusSeconds(2)))
                .isInstanceOf(IllegalStateException.class);

        Invitation expired = newInvitation();
        Instant afterExpiry = expired.expiresAt().plusSeconds(1);
        assertThatThrownBy(() -> expired.accept(afterExpiry))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> expired.revoke(afterExpiry))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void acceptERevokeExigemInstanteNaoNulo() {
        Invitation invitation = newInvitation();
        assertThatThrownBy(() -> invitation.accept(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> invitation.revoke(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void createRejeitaEmailInvalido() {
        assertThatThrownBy(() ->
                        Invitation.create(
                                ORG_ID,
                                null,
                                Role.AGENT,
                                null,
                                "hash",
                                INVITED_BY,
                                NOW,
                                Duration.ofHours(1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("E-mail do convite inválido.");
        assertThatThrownBy(() ->
                        Invitation.create(
                                ORG_ID,
                                "   ",
                                Role.AGENT,
                                null,
                                "hash",
                                INVITED_BY,
                                NOW,
                                Duration.ofHours(1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() ->
                        Invitation.create(
                                ORG_ID,
                                "sem-arroba",
                                Role.AGENT,
                                null,
                                "hash",
                                INVITED_BY,
                                NOW,
                                Duration.ofHours(1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() ->
                        Invitation.create(
                                ORG_ID,
                                "a".repeat(155) + "@example.com",
                                Role.AGENT,
                                null,
                                "hash",
                                INVITED_BY,
                                NOW,
                                Duration.ofHours(1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("E-mail do convite é muito longo.");
    }

    @Test
    void createNaoPermitePapelOrgAdminNemTtlNaoPositivo() {
        assertThatThrownBy(() ->
                        Invitation.create(
                                ORG_ID,
                                "novo@example.com",
                                Role.ORG_ADMIN,
                                null,
                                "hash",
                                INVITED_BY,
                                NOW,
                                Duration.ofHours(1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Convites não podem atribuir o papel ORG_ADMIN.");
        assertThatThrownBy(() ->
                        Invitation.create(
                                ORG_ID,
                                "novo@example.com",
                                null,
                                null,
                                "hash",
                                INVITED_BY,
                                NOW,
                                Duration.ofHours(1)))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() ->
                        Invitation.create(
                                ORG_ID,
                                "novo@example.com",
                                Role.AGENT,
                                null,
                                "hash",
                                INVITED_BY,
                                NOW,
                                Duration.ZERO))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Validade do convite deve ser positiva.");
        assertThatThrownBy(() ->
                        Invitation.create(
                                ORG_ID,
                                "novo@example.com",
                                Role.AGENT,
                                null,
                                "hash",
                                INVITED_BY,
                                NOW,
                                Duration.ofHours(-1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() ->
                        Invitation.create(
                                ORG_ID,
                                "novo@example.com",
                                Role.AGENT,
                                null,
                                "hash",
                                INVITED_BY,
                                null,
                                Duration.ofHours(1)))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() ->
                        Invitation.create(
                                ORG_ID,
                                "novo@example.com",
                                Role.AGENT,
                                null,
                                "hash",
                                INVITED_BY,
                                NOW,
                                null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void reconstitutePreservaEstadoAceitoOuRevogado() {
        UUID id = UUID.randomUUID();
        Invitation accepted =
                Invitation.reconstitute(
                        id,
                        ORG_ID,
                        "novo@example.com",
                        Role.MANAGER,
                        DEPT_ID,
                        "hash",
                        INVITED_BY,
                        NOW.plusSeconds(100),
                        NOW.plusSeconds(50),
                        null,
                        NOW,
                        NOW.plusSeconds(50));

        assertThat(accepted.id()).isEqualTo(id);
        assertThat(accepted.acceptedAt()).isEqualTo(NOW.plusSeconds(50));
        assertThat(accepted.expiresAt()).isEqualTo(NOW.plusSeconds(100));
        assertThat(accepted.status(NOW.plusSeconds(60))).isEqualTo(InvitationStatus.ACCEPTED);
        assertThat(accepted.revokedAt()).isNull();

        Invitation revoked =
                Invitation.reconstitute(
                        id,
                        ORG_ID,
                        "novo@example.com",
                        Role.AGENT,
                        null,
                        "hash",
                        INVITED_BY,
                        NOW.plusSeconds(100),
                        null,
                        NOW.plusSeconds(40),
                        NOW,
                        NOW.plusSeconds(40));
        assertThat(revoked.revokedAt()).isEqualTo(NOW.plusSeconds(40));
        assertThat(revoked.status(NOW.plusSeconds(60))).isEqualTo(InvitationStatus.REVOKED);
    }
}
