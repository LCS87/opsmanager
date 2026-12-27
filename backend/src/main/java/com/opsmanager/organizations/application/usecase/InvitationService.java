package com.opsmanager.organizations.application.usecase;

import com.opsmanager.organizations.application.command.AcceptInvitationCommand;
import com.opsmanager.organizations.application.command.CreateInvitationCommand;
import com.opsmanager.organizations.application.port.in.InvitationUseCase;
import com.opsmanager.organizations.application.port.out.UserDirectory;
import com.opsmanager.organizations.application.port.out.UserInfo;
import com.opsmanager.organizations.application.query.InvitationAcceptedView;
import com.opsmanager.organizations.application.query.InvitationCreatedView;
import com.opsmanager.organizations.application.query.InvitationView;
import com.opsmanager.organizations.domain.model.Department;
import com.opsmanager.organizations.domain.model.Invitation;
import com.opsmanager.organizations.domain.model.InvitationStatus;
import com.opsmanager.organizations.domain.model.Membership;
import com.opsmanager.organizations.domain.model.Organization;
import com.opsmanager.organizations.domain.model.OrganizationStatus;
import com.opsmanager.organizations.domain.port.DepartmentRepository;
import com.opsmanager.organizations.domain.port.InvitationRepository;
import com.opsmanager.organizations.domain.port.MembershipRepository;
import com.opsmanager.organizations.domain.port.OrganizationRepository;
import com.opsmanager.shared.application.exception.BusinessRuleException;
import com.opsmanager.shared.application.exception.ConflictException;
import com.opsmanager.shared.application.exception.ResourceNotFoundException;
import com.opsmanager.shared.application.exception.UnprocessableEntityException;
import com.opsmanager.shared.application.port.AuditActions;
import com.opsmanager.shared.application.port.AuditEvent;
import com.opsmanager.shared.application.port.AuditPublisher;
import com.opsmanager.shared.application.port.PasswordHasher;
import com.opsmanager.shared.application.security.Actor;
import com.opsmanager.shared.application.security.PasswordPolicy;
import com.opsmanager.shared.application.security.SecureTokens;
import com.opsmanager.shared.domain.security.Role;
import java.time.Clock;
import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Convites: criação (token opaco exibido uma vez), listagem, revogação e aceite público. */
@Service
public class InvitationService implements InvitationUseCase {

    private static final int MAX_NAME_LENGTH = 120;

    private final InvitationRepository invitationRepository;
    private final DepartmentRepository departmentRepository;
    private final MembershipRepository membershipRepository;
    private final OrganizationRepository organizationRepository;
    private final UserDirectory userDirectory;
    private final PasswordHasher passwordHasher;
    private final AuditPublisher auditPublisher;
    private final Clock clock;

    public InvitationService(
            InvitationRepository invitationRepository,
            DepartmentRepository departmentRepository,
            MembershipRepository membershipRepository,
            OrganizationRepository organizationRepository,
            UserDirectory userDirectory,
            PasswordHasher passwordHasher,
            AuditPublisher auditPublisher,
            Clock clock) {
        this.invitationRepository = invitationRepository;
        this.departmentRepository = departmentRepository;
        this.membershipRepository = membershipRepository;
        this.organizationRepository = organizationRepository;
        this.userDirectory = userDirectory;
        this.passwordHasher = passwordHasher;
        this.auditPublisher = auditPublisher;
        this.clock = clock;
    }

    @Override
    @Transactional
    public InvitationCreatedView create(Actor actor, CreateInvitationCommand command) {
        UUID organizationId = actor.organizationId();
        String email = normalizeEmail(command.email());
        Role role = MemberService.parseRole(command.role());
        if (role == Role.ORG_ADMIN) {
            throw new BusinessRuleException("Convites não podem atribuir o papel ORG_ADMIN.");
        }
        Department department = null;
        if (command.departmentId() != null) {
            department = loadActiveDepartment(organizationId, command.departmentId());
        }
        Optional<UserInfo> existingUser = userDirectory.findByEmail(email);
        if (existingUser.isPresent()) {
            membershipRepository
                    .findByOrganizationAndUser(organizationId, existingUser.get().id())
                    .filter(Membership::isActive)
                    .ifPresent(membership -> {
                        throw new ConflictException("Este e-mail já pertence à organização.");
                    });
        }
        Instant now = clock.instant();
        boolean hasPending =
                invitationRepository.findByOrganization(organizationId).stream()
                        .anyMatch(invitation ->
                                invitation.email().equals(email) && invitation.isPending(now));
        if (hasPending) {
            throw new ConflictException("Já existe um convite pendente para este e-mail.");
        }

        String token = SecureTokens.generate();
        String tokenHash = SecureTokens.sha256Hex(token);
        Invitation invitation =
                Invitation.create(
                        organizationId,
                        email,
                        role,
                        department == null ? null : department.id(),
                        tokenHash,
                        actor.userId(),
                        now,
                        Invitation.DEFAULT_TTL);
        Invitation saved = invitationRepository.save(invitation);
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("email", saved.email());
        after.put("role", saved.role().name());
        after.put(
                "departmentId",
                saved.departmentId() == null ? null : saved.departmentId().toString());
        after.put("expiresAt", saved.expiresAt().toString());
        auditPublisher.publish(
                AuditEvent.of(
                                organizationId,
                                actor.userId(),
                                actor.email(),
                                AuditActions.INVITATION_CREATED,
                                "Invitation",
                                saved.id().toString(),
                                "Convite criado para " + saved.email() + ".")
                        .withStates(null, after));
        return new InvitationCreatedView(
                saved.id(),
                saved.email(),
                saved.role().name(),
                saved.departmentId(),
                department == null ? null : department.name(),
                saved.status(now).name(),
                saved.expiresAt(),
                saved.createdAt(),
                token);
    }

    @Override
    @Transactional(readOnly = true)
    public List<InvitationView> list(Actor actor, String statusRaw) {
        InvitationStatus filter = parseOptionalStatus(statusRaw);
        Instant now = clock.instant();
        Map<UUID, String> departmentNames = departmentNames(actor.organizationId());
        return invitationRepository.findByOrganization(actor.organizationId()).stream()
                .filter(invitation -> filter == null || invitation.status(now) == filter)
                .map(invitation -> toView(invitation, departmentNames, now))
                .toList();
    }

    @Override
    @Transactional
    public void revoke(Actor actor, UUID invitationId) {
        Invitation invitation =
                invitationRepository
                        .findById(actor.organizationId(), invitationId)
                        .orElseThrow(
                                () -> new ResourceNotFoundException("Convite não encontrado."));
        Instant now = clock.instant();
        switch (invitation.status(now)) {
            case ACCEPTED ->
                    throw new BusinessRuleException(
                            "Convite já foi aceito e não pode ser revogado.");
            case REVOKED -> {
                return;
            }
            case EXPIRED ->
                    throw new BusinessRuleException("Convite expirado não pode ser revogado.");
            case PENDING -> {
                // segue para revogação
            }
        }
        invitation.revoke(now);
        Invitation saved = invitationRepository.save(invitation);
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("email", saved.email());
        after.put("status", InvitationStatus.REVOKED.name());
        auditPublisher.publish(
                AuditEvent.of(
                                actor.organizationId(),
                                actor.userId(),
                                actor.email(),
                                AuditActions.INVITATION_REVOKED,
                                "Invitation",
                                saved.id().toString(),
                                "Convite de " + saved.email() + " revogado.")
                        .withStates(null, after));
    }

    @Override
    @Transactional
    public InvitationAcceptedView accept(AcceptInvitationCommand command) {
        String token = command.token() == null ? "" : command.token().trim();
        if (token.isEmpty()) {
            throw new ResourceNotFoundException("Convite inválido.");
        }
        Invitation invitation =
                invitationRepository
                        .findByTokenHash(SecureTokens.sha256Hex(token))
                        .orElseThrow(() -> new ResourceNotFoundException("Convite inválido."));
        Instant now = clock.instant();
        switch (invitation.status(now)) {
            case ACCEPTED -> throw new BusinessRuleException("Convite já foi aceito.");
            case REVOKED -> throw new BusinessRuleException("Convite foi revogado.");
            case EXPIRED ->
                    throw new BusinessRuleException("Convite expirado. Solicite um novo convite.");
            case PENDING -> {
                // segue para aceite
            }
        }
        UUID organizationId = invitation.organizationId();
        Organization organization =
                organizationRepository
                        .findById(organizationId)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Organização do convite não encontrada."));
        if (organization.status() != OrganizationStatus.ACTIVE) {
            throw new BusinessRuleException("A organização do convite não está ativa.");
        }
        if (invitation.departmentId() != null) {
            loadActiveDepartment(organizationId, invitation.departmentId());
        }

        Optional<UserInfo> existingUser = userDirectory.findByEmail(invitation.email());
        UserInfo user;
        if (existingUser.isPresent()) {
            user = existingUser.get();
        } else {
            String name = validateName(command.name());
            PasswordPolicy.validate(command.password());
            String passwordHash = passwordHasher.hash(command.password());
            user = userDirectory.createUser(name, invitation.email(), passwordHash);
        }

        Membership membership =
                membershipRepository
                        .findByOrganizationAndUser(organizationId, user.id())
                        .map(existing -> {
                            if (existing.isActive()) {
                                throw new ConflictException(
                                        "Este e-mail já pertence à organização.");
                            }
                            existing.changeRole(invitation.role(), now);
                            existing.changeDepartment(invitation.departmentId(), now);
                            existing.activate(now);
                            return existing;
                        })
                        .orElseGet(() ->
                                Membership.create(
                                        organizationId,
                                        user.id(),
                                        invitation.departmentId(),
                                        invitation.role(),
                                        now));
        Membership savedMembership = membershipRepository.save(membership);

        invitation.accept(now);
        invitationRepository.save(invitation);

        Map<String, Object> after = new LinkedHashMap<>();
        after.put("email", invitation.email());
        after.put("role", invitation.role().name());
        after.put(
                "departmentId",
                invitation.departmentId() == null ? null : invitation.departmentId().toString());
        after.put("userId", user.id().toString());
        after.put("membershipId", savedMembership.id().toString());
        auditPublisher.publish(
                AuditEvent.of(
                                organizationId,
                                user.id(),
                                invitation.email(),
                                AuditActions.INVITATION_ACCEPTED,
                                "Membership",
                                savedMembership.id().toString(),
                                "Convite aceito; usuário ingressou na organização "
                                        + organization.name()
                                        + ".")
                        .withStates(null, after));
        return new InvitationAcceptedView(
                organizationId, organization.name(), invitation.email(), invitation.role().name());
    }

    private Department loadActiveDepartment(UUID organizationId, UUID departmentId) {
        return departmentRepository
                .findById(organizationId, departmentId)
                .filter(Department::active)
                .orElseThrow(() ->
                        new UnprocessableEntityException(
                                "Departamento informado não existe ou está inativo."));
    }

    private Map<UUID, String> departmentNames(UUID organizationId) {
        Map<UUID, String> names = new HashMap<>();
        for (Department department :
                departmentRepository.findByOrganization(organizationId, null, null)) {
            names.put(department.id(), department.name());
        }
        return names;
    }

    private static InvitationView toView(
            Invitation invitation, Map<UUID, String> departmentNames, Instant now) {
        return new InvitationView(
                invitation.id(),
                invitation.email(),
                invitation.role().name(),
                invitation.departmentId(),
                invitation.departmentId() == null
                        ? null
                        : departmentNames.get(invitation.departmentId()),
                invitation.status(now).name(),
                invitation.invitedBy(),
                invitation.expiresAt(),
                invitation.acceptedAt(),
                invitation.revokedAt(),
                invitation.createdAt());
    }

    private static String normalizeEmail(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new BusinessRuleException("E-mail é obrigatório.");
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT);
        if (!normalized.contains("@")
                || normalized.startsWith("@")
                || normalized.endsWith("@")
                || normalized.length() > Invitation.MAX_EMAIL_LENGTH) {
            throw new BusinessRuleException("E-mail inválido.");
        }
        return normalized;
    }

    private static String validateName(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new BusinessRuleException("Nome é obrigatório.");
        }
        String trimmed = raw.trim();
        if (trimmed.length() > MAX_NAME_LENGTH) {
            throw new BusinessRuleException(
                    "Nome deve ter no máximo " + MAX_NAME_LENGTH + " caracteres.");
        }
        return trimmed;
    }

    private static InvitationStatus parseOptionalStatus(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return InvitationStatus.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new BusinessRuleException(
                    "Status de convite inválido. Valores aceitos: PENDING, ACCEPTED, REVOKED,"
                            + " EXPIRED.");
        }
    }
}
