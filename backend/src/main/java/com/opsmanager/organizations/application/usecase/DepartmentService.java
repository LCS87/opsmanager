package com.opsmanager.organizations.application.usecase;

import com.opsmanager.organizations.application.command.CreateDepartmentCommand;
import com.opsmanager.organizations.application.command.UpdateDepartmentCommand;
import com.opsmanager.organizations.application.port.in.DepartmentUseCase;
import com.opsmanager.organizations.application.query.DepartmentView;
import com.opsmanager.organizations.domain.model.Department;
import com.opsmanager.organizations.domain.port.DepartmentRepository;
import com.opsmanager.organizations.domain.port.MembershipRepository;
import com.opsmanager.shared.application.exception.BusinessRuleException;
import com.opsmanager.shared.application.exception.ConflictException;
import com.opsmanager.shared.application.exception.ResourceNotFoundException;
import com.opsmanager.shared.application.port.AuditActions;
import com.opsmanager.shared.application.port.AuditEvent;
import com.opsmanager.shared.application.port.AuditPublisher;
import com.opsmanager.shared.application.security.Actor;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Departamentos da organização: criação, renomeação e (des)ativação com bloqueio por vínculos. */
@Service
public class DepartmentService implements DepartmentUseCase {

    private final DepartmentRepository departmentRepository;
    private final MembershipRepository membershipRepository;
    private final AuditPublisher auditPublisher;
    private final Clock clock;

    public DepartmentService(
            DepartmentRepository departmentRepository,
            MembershipRepository membershipRepository,
            AuditPublisher auditPublisher,
            Clock clock) {
        this.departmentRepository = departmentRepository;
        this.membershipRepository = membershipRepository;
        this.auditPublisher = auditPublisher;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public List<DepartmentView> list(Actor actor, Boolean active, String q) {
        String query = q == null || q.isBlank() ? null : q.trim();
        return departmentRepository
                .findByOrganization(actor.organizationId(), active, query)
                .stream()
                .map(DepartmentService::toView)
                .toList();
    }

    @Override
    @Transactional
    public DepartmentView create(Actor actor, CreateDepartmentCommand command) {
        String name = validateName(command.name());
        ensureNameAvailable(actor.organizationId(), name, null);
        Instant now = clock.instant();
        Department department =
                departmentRepository.save(Department.create(actor.organizationId(), name, now));
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("name", department.name());
        after.put("active", department.active());
        auditPublisher.publish(
                AuditEvent.of(
                                actor.organizationId(),
                                actor.userId(),
                                actor.email(),
                                AuditActions.DEPARTMENT_CREATED,
                                "Department",
                                department.id().toString(),
                                "Departamento " + department.name() + " criado.")
                        .withStates(null, after));
        return toView(department);
    }

    @Override
    @Transactional
    public DepartmentView update(Actor actor, UUID id, UpdateDepartmentCommand command) {
        if (command.name() == null && command.active() == null) {
            throw new BusinessRuleException(
                    "Informe ao menos um campo para atualizar (name ou active).");
        }
        Department department = load(actor.organizationId(), id);
        Instant now = clock.instant();
        Map<String, Object> before = stateOf(department);
        String previousName = department.name();
        boolean wasActive = department.active();
        boolean renamed = false;
        boolean deactivated = false;

        if (command.name() != null) {
            String newName = validateName(command.name());
            if (!newName.equals(department.name())) {
                ensureNameAvailable(actor.organizationId(), newName, department.id());
                department.rename(newName, now);
                renamed = true;
            }
        }
        if (command.active() != null) {
            if (Boolean.TRUE.equals(command.active()) && !department.active()) {
                department.activate(now);
            } else if (Boolean.FALSE.equals(command.active()) && department.active()) {
                ensureCanDeactivate(actor.organizationId(), department);
                department.deactivate(now);
                deactivated = true;
            }
        }
        Department saved = departmentRepository.save(department);
        Map<String, Object> after = stateOf(saved);

        if (renamed || (saved.active() && !wasActive)) {
            String summary =
                    renamed
                            ? "Departamento renomeado de "
                                    + previousName
                                    + " para "
                                    + saved.name()
                                    + "."
                            : "Departamento " + saved.name() + " reativado.";
            auditPublisher.publish(
                    AuditEvent.of(
                                    actor.organizationId(),
                                    actor.userId(),
                                    actor.email(),
                                    AuditActions.DEPARTMENT_UPDATED,
                                    "Department",
                                    saved.id().toString(),
                                    summary)
                            .withStates(before, after));
        }
        if (deactivated) {
            auditPublisher.publish(
                    AuditEvent.of(
                                    actor.organizationId(),
                                    actor.userId(),
                                    actor.email(),
                                    AuditActions.DEPARTMENT_DEACTIVATED,
                                    "Department",
                                    saved.id().toString(),
                                    "Departamento " + saved.name() + " desativado.")
                            .withStates(before, after));
        }
        return toView(saved);
    }

    @Override
    @Transactional
    public void deactivate(Actor actor, UUID id) {
        Department department = load(actor.organizationId(), id);
        if (!department.active()) {
            return;
        }
        ensureCanDeactivate(actor.organizationId(), department);
        Instant now = clock.instant();
        Map<String, Object> before = stateOf(department);
        department.deactivate(now);
        Department saved = departmentRepository.save(department);
        auditPublisher.publish(
                AuditEvent.of(
                                actor.organizationId(),
                                actor.userId(),
                                actor.email(),
                                AuditActions.DEPARTMENT_DEACTIVATED,
                                "Department",
                                saved.id().toString(),
                                "Departamento " + saved.name() + " desativado.")
                        .withStates(before, stateOf(saved)));
    }

    private Department load(UUID organizationId, UUID id) {
        return departmentRepository
                .findById(organizationId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Departamento não encontrado."));
    }

    private void ensureNameAvailable(UUID organizationId, String name, UUID ignoreDepartmentId) {
        departmentRepository
                .findByOrganizationAndNameIgnoreCase(organizationId, name)
                .filter(existing -> !existing.id().equals(ignoreDepartmentId))
                .ifPresent(existing -> {
                    throw new ConflictException("Já existe um departamento com este nome.");
                });
    }

    private void ensureCanDeactivate(UUID organizationId, Department department) {
        long activeMembers =
                membershipRepository.countActiveByOrganizationAndDepartment(
                        organizationId, department.id());
        if (activeMembers > 0) {
            throw new ConflictException(
                    "Não é possível desativar o departamento: existem membros ativos vinculados."
                            + " Reatribua-os antes de continuar.");
        }
    }

    private static String validateName(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new BusinessRuleException("Nome do departamento é obrigatório.");
        }
        String trimmed = raw.trim();
        if (trimmed.length() > Department.MAX_NAME_LENGTH) {
            throw new BusinessRuleException(
                    "Nome do departamento deve ter no máximo "
                            + Department.MAX_NAME_LENGTH
                            + " caracteres.");
        }
        return trimmed;
    }

    private static Map<String, Object> stateOf(Department department) {
        Map<String, Object> state = new LinkedHashMap<>();
        state.put("name", department.name());
        state.put("active", department.active());
        return state;
    }

    private static DepartmentView toView(Department department) {
        return new DepartmentView(
                department.id(),
                department.name(),
                department.active(),
                department.createdAt(),
                department.updatedAt());
    }
}
