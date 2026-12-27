package com.opsmanager.organizations.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.opsmanager.organizations.application.command.UpdateMemberCommand;
import com.opsmanager.organizations.application.port.out.MemberQueryPort;
import com.opsmanager.organizations.application.query.MemberFilter;
import com.opsmanager.organizations.application.query.MemberSearchCriteria;
import com.opsmanager.organizations.application.query.MemberView;
import com.opsmanager.organizations.domain.model.Department;
import com.opsmanager.organizations.domain.model.Membership;
import com.opsmanager.organizations.domain.model.MembershipStatus;
import com.opsmanager.organizations.domain.port.DepartmentRepository;
import com.opsmanager.organizations.domain.port.MembershipRepository;
import com.opsmanager.shared.application.PagedResult;
import com.opsmanager.shared.application.exception.BusinessRuleException;
import com.opsmanager.shared.application.exception.ResourceNotFoundException;
import com.opsmanager.shared.application.exception.UnprocessableEntityException;
import com.opsmanager.shared.application.port.AuditActions;
import com.opsmanager.shared.application.port.AuditEvent;
import com.opsmanager.shared.application.port.AuditPublisher;
import com.opsmanager.shared.application.port.SessionRevoker;
import com.opsmanager.shared.application.security.Actor;
import com.opsmanager.shared.domain.security.Role;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Regras de {@link MemberService} difíceis de exercitar só pela API — em especial a proteção do
 * último ORG_ADMIN ativo, a autoalteração e o caminho sem alterações (no-op).
 */
@ExtendWith(MockitoExtension.class)
class MemberServiceTest {

    private static final Instant NOW = Instant.parse("2026-06-15T12:00:00Z");
    private static final UUID ORG_ID = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
    private static final UUID ACTOR_ID = UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb");
    private static final UUID TARGET_USER_ID =
            UUID.fromString("cccccccc-cccc-cccc-cccc-cccccccccccc");
    private static final UUID MEMBERSHIP_ID =
            UUID.fromString("dddddddd-dddd-dddd-dddd-dddddddddddd");
    private static final UUID DEPARTMENT_ID =
            UUID.fromString("eeeeeeee-eeee-eeee-eeee-eeeeeeeeeeee");

    @Mock private MembershipRepository membershipRepository;
    @Mock private DepartmentRepository departmentRepository;
    @Mock private MemberQueryPort memberQueryPort;
    @Mock private SessionRevoker sessionRevoker;
    @Mock private AuditPublisher auditPublisher;

    private MemberService service;
    private Actor actor;

    @BeforeEach
    void setUp() {
        service =
                new MemberService(
                        membershipRepository,
                        departmentRepository,
                        memberQueryPort,
                        sessionRevoker,
                        auditPublisher,
                        Clock.fixed(NOW, ZoneOffset.UTC));
        actor = new Actor(ACTOR_ID, ORG_ID, Role.ORG_ADMIN, "Admin Ator", "admin@example.com");
    }

    private static Membership membership(UUID userId, Role role, MembershipStatus status) {
        return Membership.reconstitute(
                MEMBERSHIP_ID, ORG_ID, userId, null, role, status, NOW.minusSeconds(3600), NOW);
    }

    private static MemberView view(UUID userId, Role role, MembershipStatus status) {
        return new MemberView(
                MEMBERSHIP_ID,
                userId,
                "Alvo",
                "alvo@example.com",
                role.name(),
                status.name(),
                null,
                null,
                NOW.minusSeconds(3600),
                NOW);
    }

    @Test
    void ultimoOrgAdminAtivoNaoPodeSerRebaixadoOuDesativado() {
        Membership target = membership(TARGET_USER_ID, Role.ORG_ADMIN, MembershipStatus.ACTIVE);
        when(membershipRepository.findById(ORG_ID, MEMBERSHIP_ID)).thenReturn(Optional.of(target));
        when(membershipRepository.countActiveByOrganizationAndRole(ORG_ID, Role.ORG_ADMIN))
                .thenReturn(1L);

        assertThatThrownBy(() ->
                        service.update(
                                actor,
                                MEMBERSHIP_ID,
                                new UpdateMemberCommand("MANAGER", null, null)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("A organização precisa de pelo menos um ORG_ADMIN ativo.");
        assertThatThrownBy(() ->
                        service.update(
                                actor,
                                MEMBERSHIP_ID,
                                new UpdateMemberCommand(null, null, "DISABLED")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("A organização precisa de pelo menos um ORG_ADMIN ativo.");

        verify(membershipRepository, never()).save(any());
        verify(sessionRevoker, never()).revokeAllForUser(any());
        verify(auditPublisher, never()).publish(any());
    }

    @Test
    void orgAdminPodeSerRebaixadoQuandoHaOutroAdminAtivo() {
        Membership target = membership(TARGET_USER_ID, Role.ORG_ADMIN, MembershipStatus.ACTIVE);
        when(membershipRepository.findById(ORG_ID, MEMBERSHIP_ID)).thenReturn(Optional.of(target));
        when(membershipRepository.countActiveByOrganizationAndRole(ORG_ID, Role.ORG_ADMIN))
                .thenReturn(2L);
        when(memberQueryPort.findById(ORG_ID, MEMBERSHIP_ID))
                .thenReturn(
                        Optional.of(view(TARGET_USER_ID, Role.MANAGER, MembershipStatus.ACTIVE)));

        MemberView result =
                service.update(
                        actor, MEMBERSHIP_ID, new UpdateMemberCommand("MANAGER", null, null));

        assertThat(result.role()).isEqualTo("MANAGER");
        assertThat(target.role()).isEqualTo(Role.MANAGER);
        assertThat(target.updatedAt()).isEqualTo(NOW);
        verify(membershipRepository).save(target);
        verify(sessionRevoker).revokeAllForUser(TARGET_USER_ID);
        ArgumentCaptor<AuditEvent> event = ArgumentCaptor.forClass(AuditEvent.class);
        verify(auditPublisher).publish(event.capture());
        assertThat(event.getValue().action()).isEqualTo(AuditActions.MEMBER_ROLE_CHANGED);
        assertThat(event.getValue().beforeState()).containsEntry("role", "ORG_ADMIN");
        assertThat(event.getValue().afterState()).containsEntry("role", "MANAGER");
    }

    @Test
    void orgAdminInativoNaoAcionaProtecaoDoUltimoAdmin() {
        Membership target = membership(TARGET_USER_ID, Role.ORG_ADMIN, MembershipStatus.DISABLED);
        when(membershipRepository.findById(ORG_ID, MEMBERSHIP_ID)).thenReturn(Optional.of(target));
        when(memberQueryPort.findById(ORG_ID, MEMBERSHIP_ID))
                .thenReturn(
                        Optional.of(view(TARGET_USER_ID, Role.ORG_ADMIN, MembershipStatus.ACTIVE)));

        service.update(actor, MEMBERSHIP_ID, new UpdateMemberCommand(null, null, "ACTIVE"));

        verify(membershipRepository, never()).countActiveByOrganizationAndRole(any(), any());
        verify(membershipRepository).save(target);
        assertThat(target.status()).isEqualTo(MembershipStatus.ACTIVE);
        ArgumentCaptor<AuditEvent> event = ArgumentCaptor.forClass(AuditEvent.class);
        verify(auditPublisher).publish(event.capture());
        assertThat(event.getValue().action()).isEqualTo(AuditActions.MEMBER_REACTIVATED);
    }

    @Test
    void atualizacaoSemMudancasNaoPersisteNemAudita() {
        Membership target = membership(TARGET_USER_ID, Role.AGENT, MembershipStatus.ACTIVE);
        when(membershipRepository.findById(ORG_ID, MEMBERSHIP_ID)).thenReturn(Optional.of(target));
        when(memberQueryPort.findById(ORG_ID, MEMBERSHIP_ID))
                .thenReturn(Optional.of(view(TARGET_USER_ID, Role.AGENT, MembershipStatus.ACTIVE)));

        MemberView result =
                service.update(
                        actor, MEMBERSHIP_ID, new UpdateMemberCommand("AGENT", null, "ACTIVE"));

        assertThat(result.role()).isEqualTo("AGENT");
        verify(membershipRepository, never()).save(any());
        verify(sessionRevoker, never()).revokeAllForUser(any());
        verify(auditPublisher, never()).publish(any());
    }

    @Test
    void atorNaoPodeAlterarProprioPapelOuStatus() {
        Membership own = membership(ACTOR_ID, Role.ORG_ADMIN, MembershipStatus.ACTIVE);
        when(membershipRepository.findById(ORG_ID, MEMBERSHIP_ID)).thenReturn(Optional.of(own));

        assertThatThrownBy(() ->
                        service.update(
                                actor, MEMBERSHIP_ID, new UpdateMemberCommand("AGENT", null, null)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("Você não pode alterar seu próprio papel ou status de membership.");
        assertThatThrownBy(() ->
                        service.update(
                                actor,
                                MEMBERSHIP_ID,
                                new UpdateMemberCommand(null, null, "DISABLED")))
                .isInstanceOf(BusinessRuleException.class);

        verify(membershipRepository, never()).save(any());
    }

    @Test
    void alterarSomenteDepartamentoDoProprioMembroEhPermitido() {
        Membership own = membership(ACTOR_ID, Role.ORG_ADMIN, MembershipStatus.ACTIVE);
        Department department =
                Department.reconstitute(
                        DEPARTMENT_ID,
                        ORG_ID,
                        "TI",
                        true,
                        NOW.minusSeconds(100),
                        NOW.minusSeconds(100));
        when(membershipRepository.findById(ORG_ID, MEMBERSHIP_ID)).thenReturn(Optional.of(own));
        when(departmentRepository.findById(ORG_ID, DEPARTMENT_ID))
                .thenReturn(Optional.of(department));
        when(memberQueryPort.findById(ORG_ID, MEMBERSHIP_ID))
                .thenReturn(
                        Optional.of(
                                new MemberView(
                                        MEMBERSHIP_ID,
                                        ACTOR_ID,
                                        "Admin Ator",
                                        "admin@example.com",
                                        "ORG_ADMIN",
                                        "ACTIVE",
                                        DEPARTMENT_ID,
                                        "TI",
                                        NOW.minusSeconds(3600),
                                        NOW)));

        MemberView result =
                service.update(
                        actor, MEMBERSHIP_ID, new UpdateMemberCommand(null, DEPARTMENT_ID, null));

        assertThat(result.departmentId()).isEqualTo(DEPARTMENT_ID);
        assertThat(own.departmentId()).isEqualTo(DEPARTMENT_ID);
        verify(membershipRepository).save(own);
        verify(sessionRevoker, never()).revokeAllForUser(any());
        ArgumentCaptor<AuditEvent> event = ArgumentCaptor.forClass(AuditEvent.class);
        verify(auditPublisher).publish(event.capture());
        assertThat(event.getValue().action()).isEqualTo(AuditActions.MEMBER_DEPARTMENT_CHANGED);
    }

    @Test
    void departamentoInexistenteOuInativoRetorna422() {
        Membership target = membership(TARGET_USER_ID, Role.AGENT, MembershipStatus.ACTIVE);
        when(membershipRepository.findById(ORG_ID, MEMBERSHIP_ID)).thenReturn(Optional.of(target));
        when(departmentRepository.findById(ORG_ID, DEPARTMENT_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() ->
                        service.update(
                                actor,
                                MEMBERSHIP_ID,
                                new UpdateMemberCommand(null, DEPARTMENT_ID, null)))
                .isInstanceOf(UnprocessableEntityException.class)
                .hasMessage("Departamento informado não existe ou está inativo.");

        Department inactive =
                Department.reconstitute(
                        DEPARTMENT_ID,
                        ORG_ID,
                        "TI",
                        false,
                        NOW.minusSeconds(100),
                        NOW.minusSeconds(100));
        when(departmentRepository.findById(ORG_ID, DEPARTMENT_ID))
                .thenReturn(Optional.of(inactive));

        assertThatThrownBy(() ->
                        service.update(
                                actor,
                                MEMBERSHIP_ID,
                                new UpdateMemberCommand(null, DEPARTMENT_ID, null)))
                .isInstanceOf(UnprocessableEntityException.class);
        verify(membershipRepository, never()).save(any());
    }

    @Test
    void membroInexistenteRetorna404() {
        when(membershipRepository.findById(ORG_ID, MEMBERSHIP_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() ->
                        service.update(
                                actor, MEMBERSHIP_ID, new UpdateMemberCommand("AGENT", null, null)))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Membro não encontrado.");
    }

    @Test
    void desativacaoDeMembroNaoAdminRevogaSessoesEAudita() {
        Membership target = membership(TARGET_USER_ID, Role.AGENT, MembershipStatus.ACTIVE);
        when(membershipRepository.findById(ORG_ID, MEMBERSHIP_ID)).thenReturn(Optional.of(target));
        when(memberQueryPort.findById(ORG_ID, MEMBERSHIP_ID))
                .thenReturn(
                        Optional.of(view(TARGET_USER_ID, Role.AGENT, MembershipStatus.DISABLED)));

        service.update(actor, MEMBERSHIP_ID, new UpdateMemberCommand(null, null, "DISABLED"));

        assertThat(target.status()).isEqualTo(MembershipStatus.DISABLED);
        verify(sessionRevoker).revokeAllForUser(TARGET_USER_ID);
        ArgumentCaptor<AuditEvent> event = ArgumentCaptor.forClass(AuditEvent.class);
        verify(auditPublisher).publish(event.capture());
        assertThat(event.getValue().action()).isEqualTo(AuditActions.MEMBER_DISABLED);
    }

    @Test
    void listValidaPaginacaoEPapelEStatus() {
        assertThatThrownBy(
                        () -> service.list(actor, new MemberFilter(null, null, null, null), -1, 20))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("page");
        assertThatThrownBy(
                        () -> service.list(actor, new MemberFilter(null, null, null, null), 0, 0))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("size");
        assertThatThrownBy(
                        () -> service.list(actor, new MemberFilter(null, null, null, null), 0, 101))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("size");
        assertThatThrownBy(() ->
                        service.list(actor, new MemberFilter("CHEFE", null, null, null), 0, 20))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Papel inválido");
        assertThatThrownBy(() ->
                        service.list(actor, new MemberFilter("", "APOSENTADO", null, null), 0, 20))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Status inválido");
    }

    @Test
    void listNormalizaFiltrosEPassaOrganizationIdDoAtor() {
        when(memberQueryPort.search(any())).thenReturn(PagedResult.of(List.of(), 0, 20, 0));

        service.list(actor, new MemberFilter(" manager ", "active", DEPARTMENT_ID, " ana "), 0, 20);
        service.list(actor, new MemberFilter(null, "  ", null, null), 1, 50);

        ArgumentCaptor<MemberSearchCriteria> captor =
                ArgumentCaptor.forClass(MemberSearchCriteria.class);
        verify(memberQueryPort, times(2)).search(captor.capture());
        MemberSearchCriteria first = captor.getAllValues().get(0);
        assertThat(first.organizationId()).isEqualTo(ORG_ID);
        assertThat(first.role()).isEqualTo("MANAGER");
        assertThat(first.status()).isEqualTo("ACTIVE");
        assertThat(first.departmentId()).isEqualTo(DEPARTMENT_ID);
        assertThat(first.q()).isEqualTo(" ana ");
        MemberSearchCriteria second = captor.getAllValues().get(1);
        assertThat(second.role()).isNull();
        assertThat(second.status()).isNull();
        assertThat(second.page()).isEqualTo(1);
        assertThat(second.size()).isEqualTo(50);
    }
}
