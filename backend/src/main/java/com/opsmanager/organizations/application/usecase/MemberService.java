package com.opsmanager.organizations.application.usecase;

import com.opsmanager.organizations.application.command.UpdateMemberCommand;
import com.opsmanager.organizations.application.port.in.MemberUseCase;
import com.opsmanager.organizations.application.port.out.MemberQueryPort;
import com.opsmanager.organizations.application.query.MemberFilter;
import com.opsmanager.organizations.application.query.MemberSearchCriteria;
import com.opsmanager.organizations.application.query.MemberView;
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
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Gestão de membros: listagem paginada com filtros e alteração de papel/departamento/status com
 * regra do último ORG_ADMIN, bloqueio de autoalteração de papel/status e revogação de sessões.
 */
@Service
public class MemberService implements MemberUseCase {

    private static final int MAX_PAGE_SIZE = 100;

    private final MembershipRepository membershipRepository;
    private final DepartmentRepository departmentRepository;
    private final MemberQueryPort memberQueryPort;
    private final SessionRevoker sessionRevoker;
    private final AuditPublisher auditPublisher;
    private final Clock clock;

    public MemberService(
            MembershipRepository membershipRepository,
            DepartmentRepository departmentRepository,
            MemberQueryPort memberQueryPort,
            SessionRevoker sessionRevoker,
            AuditPublisher auditPublisher,
            Clock clock) {
        this.membershipRepository = membershipRepository;
        this.departmentRepository = departmentRepository;
        this.memberQueryPort = memberQueryPort;
        this.sessionRevoker = sessionRevoker;
        this.auditPublisher = auditPublisher;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResult<MemberView> list(Actor actor, MemberFilter filter, int page, int size) {
        if (page < 0) {
            throw new BusinessRuleException("O parâmetro page deve ser maior ou igual a 0.");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new BusinessRuleException("O parâmetro size deve estar entre 1 e 100.");
        }
        String role = parseOptionalRole(filter.role());
        String status = parseOptionalStatus(filter.status());
        MemberSearchCriteria criteria =
                new MemberSearchCriteria(
                        actor.organizationId(),
                        role,
                        status,
                        filter.departmentId(),
                        filter.q(),
                        page,
                        size);
        return memberQueryPort.search(criteria);
    }

    @Override
    @Transactional
    public MemberView update(Actor actor, UUID membershipId, UpdateMemberCommand command) {
        UUID organizationId = actor.organizationId();
        Membership membership =
                membershipRepository
                        .findById(organizationId, membershipId)
                        .orElseThrow(() -> new ResourceNotFoundException("Membro não encontrado."));

        Role targetRole = command.role() != null ? parseRole(command.role()) : membership.role();
        MembershipStatus targetStatus =
                command.status() != null
                        ? parseMembershipStatus(command.status())
                        : membership.status();
        UUID targetDepartmentId = membership.departmentId();
        if (command.departmentId() != null
                && !command.departmentId().equals(membership.departmentId())) {
            ensureActiveDepartment(organizationId, command.departmentId());
            targetDepartmentId = command.departmentId();
        }

        boolean roleChanged = targetRole != membership.role();
        boolean statusChanged = targetStatus != membership.status();
        boolean departmentChanged = !Objects.equals(targetDepartmentId, membership.departmentId());

        if (!roleChanged && !statusChanged && !departmentChanged) {
            return findView(organizationId, membershipId);
        }
        if (roleChanged || statusChanged) {
            if (membership.userId().equals(actor.userId())) {
                throw new BusinessRuleException(
                        "Você não pode alterar seu próprio papel ou status de membership.");
            }
            if (membership.role() == Role.ORG_ADMIN
                    && membership.isActive()
                    && (targetRole != Role.ORG_ADMIN || targetStatus != MembershipStatus.ACTIVE)) {
                long activeAdmins =
                        membershipRepository.countActiveByOrganizationAndRole(
                                organizationId, Role.ORG_ADMIN);
                if (activeAdmins <= 1) {
                    throw new BusinessRuleException(
                            "A organização precisa de pelo menos um ORG_ADMIN ativo.");
                }
            }
        }

        Map<String, Object> before = stateOf(membership);
        Instant now = clock.instant();
        if (roleChanged) {
            membership.changeRole(targetRole, now);
        }
        if (departmentChanged) {
            membership.changeDepartment(targetDepartmentId, now);
        }
        if (statusChanged) {
            if (targetStatus == MembershipStatus.ACTIVE) {
                membership.activate(now);
            } else {
                membership.disable(now);
            }
        }
        membershipRepository.save(membership);
        if (roleChanged || statusChanged) {
            sessionRevoker.revokeAllForUser(membership.userId());
        }
        Map<String, Object> after = stateOf(membership);

        if (roleChanged) {
            publish(
                    actor,
                    AuditActions.MEMBER_ROLE_CHANGED,
                    membershipId,
                    "Papel do membro alterado de "
                            + before.get("role")
                            + " para "
                            + after.get("role")
                            + ".",
                    before,
                    after);
        }
        if (departmentChanged) {
            publish(
                    actor,
                    AuditActions.MEMBER_DEPARTMENT_CHANGED,
                    membershipId,
                    "Departamento do membro alterado.",
                    before,
                    after);
        }
        if (statusChanged) {
            boolean reactivated = targetStatus == MembershipStatus.ACTIVE;
            publish(
                    actor,
                    reactivated ? AuditActions.MEMBER_REACTIVATED : AuditActions.MEMBER_DISABLED,
                    membershipId,
                    reactivated
                            ? "Membro reativado na organização."
                            : "Membro desativado na organização; sessões revogadas.",
                    before,
                    after);
        }
        return findView(organizationId, membershipId);
    }

    private void publish(
            Actor actor,
            String action,
            UUID membershipId,
            String summary,
            Map<String, Object> before,
            Map<String, Object> after) {
        auditPublisher.publish(
                AuditEvent.of(
                                actor.organizationId(),
                                actor.userId(),
                                actor.email(),
                                action,
                                "Membership",
                                membershipId.toString(),
                                summary)
                        .withStates(before, after));
    }

    private MemberView findView(UUID organizationId, UUID membershipId) {
        return memberQueryPort
                .findById(organizationId, membershipId)
                .orElseThrow(() -> new ResourceNotFoundException("Membro não encontrado."));
    }

    private void ensureActiveDepartment(UUID organizationId, UUID departmentId) {
        departmentRepository
                .findById(organizationId, departmentId)
                .filter(department -> department.active())
                .orElseThrow(() ->
                        new UnprocessableEntityException(
                                "Departamento informado não existe ou está inativo."));
    }

    private static Map<String, Object> stateOf(Membership membership) {
        Map<String, Object> state = new LinkedHashMap<>();
        state.put("role", membership.role().name());
        state.put(
                "departmentId",
                membership.departmentId() == null ? null : membership.departmentId().toString());
        state.put("status", membership.status().name());
        return state;
    }

    static Role parseRole(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new BusinessRuleException(
                    "Papel é obrigatório. Valores aceitos: ORG_ADMIN, MANAGER, AGENT, REQUESTER,"
                            + " AUDITOR.");
        }
        try {
            return Role.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new BusinessRuleException(
                    "Papel inválido. Valores aceitos: ORG_ADMIN, MANAGER, AGENT, REQUESTER,"
                            + " AUDITOR.");
        }
    }

    static MembershipStatus parseMembershipStatus(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new BusinessRuleException(
                    "Status é obrigatório. Valores aceitos: ACTIVE, DISABLED.");
        }
        try {
            return MembershipStatus.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new BusinessRuleException("Status inválido. Valores aceitos: ACTIVE, DISABLED.");
        }
    }

    private static String parseOptionalRole(String raw) {
        return raw == null || raw.isBlank() ? null : parseRole(raw).name();
    }

    private static String parseOptionalStatus(String raw) {
        return raw == null || raw.isBlank() ? null : parseMembershipStatus(raw).name();
    }
}
