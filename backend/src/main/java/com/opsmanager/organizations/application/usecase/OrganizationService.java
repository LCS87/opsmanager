package com.opsmanager.organizations.application.usecase;

import com.opsmanager.organizations.application.command.UpdateOrganizationCommand;
import com.opsmanager.organizations.application.command.UpdateSlaPolicyCommand;
import com.opsmanager.organizations.application.port.in.OrganizationUseCase;
import com.opsmanager.organizations.application.query.OrganizationView;
import com.opsmanager.organizations.application.query.SlaPolicyView;
import com.opsmanager.organizations.domain.model.Organization;
import com.opsmanager.organizations.domain.model.SlaPolicy;
import com.opsmanager.organizations.domain.port.OrganizationRepository;
import com.opsmanager.organizations.domain.port.SlaPolicyRepository;
import com.opsmanager.shared.application.exception.BusinessRuleException;
import com.opsmanager.shared.application.exception.ResourceNotFoundException;
import com.opsmanager.shared.application.port.AuditActions;
import com.opsmanager.shared.application.port.AuditEvent;
import com.opsmanager.shared.application.port.AuditPublisher;
import com.opsmanager.shared.application.security.Actor;
import com.opsmanager.shared.domain.model.Priority;
import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Configurações da organização e políticas de SLA. */
@Service
public class OrganizationService implements OrganizationUseCase {

    private static final List<Priority> SLA_ORDER =
            List.of(Priority.CRITICAL, Priority.HIGH, Priority.MEDIUM, Priority.LOW);

    private final OrganizationRepository organizationRepository;
    private final SlaPolicyRepository slaPolicyRepository;
    private final AuditPublisher auditPublisher;
    private final Clock clock;

    public OrganizationService(
            OrganizationRepository organizationRepository,
            SlaPolicyRepository slaPolicyRepository,
            AuditPublisher auditPublisher,
            Clock clock) {
        this.organizationRepository = organizationRepository;
        this.slaPolicyRepository = slaPolicyRepository;
        this.auditPublisher = auditPublisher;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public OrganizationView get(Actor actor) {
        return toView(load(actor));
    }

    @Override
    @Transactional
    public OrganizationView update(Actor actor, UpdateOrganizationCommand command) {
        Organization organization = load(actor);
        Instant now = clock.instant();
        Map<String, Object> before = stateOf(organization);
        String name = command.name() != null ? command.name() : organization.name();
        String document = command.document() != null ? command.document() : organization.document();
        String timezone = command.timezone() != null ? command.timezone() : organization.timezone();
        try {
            organization.update(name, document, timezone, now);
        } catch (IllegalArgumentException ex) {
            throw new BusinessRuleException(ex.getMessage());
        }
        Organization saved = organizationRepository.save(organization);
        Map<String, Object> after = stateOf(saved);
        auditPublisher.publish(
                AuditEvent.of(
                                actor.organizationId(),
                                actor.userId(),
                                actor.email(),
                                AuditActions.ORGANIZATION_UPDATED,
                                "Organization",
                                saved.id().toString(),
                                "Dados da organização atualizados.")
                        .withStates(before, after));
        return toView(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SlaPolicyView> listSlaPolicies(Actor actor) {
        return slaPolicyRepository.findByOrganization(actor.organizationId()).stream()
                .sorted(Comparator.comparingInt(policy -> SLA_ORDER.indexOf(policy.priority())))
                .map(OrganizationService::toSlaView)
                .toList();
    }

    @Override
    @Transactional
    public SlaPolicyView updateSlaPolicy(
            Actor actor, String priorityRaw, UpdateSlaPolicyCommand command) {
        Priority priority = parsePriority(priorityRaw);
        if (command.responseMinutes() == null || command.resolutionMinutes() == null) {
            throw new BusinessRuleException(
                    "Informe os tempos de resposta e de resolução em minutos.");
        }
        try {
            SlaPolicy.validateTimes(command.responseMinutes(), command.resolutionMinutes());
        } catch (IllegalArgumentException ex) {
            throw new BusinessRuleException(ex.getMessage());
        }
        SlaPolicy policy =
                slaPolicyRepository
                        .findByOrganizationAndPriority(actor.organizationId(), priority)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Política de SLA não encontrada para a prioridade"
                                                + " informada."));
        Map<String, Object> before = slaStateOf(policy);
        policy.update(
                command.responseMinutes(),
                command.resolutionMinutes(),
                actor.userId(),
                clock.instant());
        SlaPolicy saved = slaPolicyRepository.save(policy);
        auditPublisher.publish(
                AuditEvent.of(
                                actor.organizationId(),
                                actor.userId(),
                                actor.email(),
                                AuditActions.SLA_POLICY_UPDATED,
                                "SlaPolicy",
                                saved.id().toString(),
                                "Política de SLA de " + priority.name() + " atualizada.")
                        .withStates(before, slaStateOf(saved)));
        return toSlaView(saved);
    }

    private Organization load(Actor actor) {
        return organizationRepository
                .findById(actor.organizationId())
                .orElseThrow(() -> new ResourceNotFoundException("Organização não encontrada."));
    }

    static Priority parsePriority(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new BusinessRuleException(
                    "Prioridade é obrigatória. Valores aceitos: LOW, MEDIUM, HIGH, CRITICAL.");
        }
        try {
            return Priority.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new BusinessRuleException(
                    "Prioridade inválida. Valores aceitos: LOW, MEDIUM, HIGH, CRITICAL.");
        }
    }

    private static Map<String, Object> stateOf(Organization organization) {
        Map<String, Object> state = new LinkedHashMap<>();
        state.put("name", organization.name());
        state.put("document", organization.document());
        state.put("timezone", organization.timezone());
        return state;
    }

    private static Map<String, Object> slaStateOf(SlaPolicy policy) {
        Map<String, Object> state = new LinkedHashMap<>();
        state.put("priority", policy.priority().name());
        state.put("responseMinutes", policy.responseMinutes());
        state.put("resolutionMinutes", policy.resolutionMinutes());
        return state;
    }

    private static OrganizationView toView(Organization organization) {
        return new OrganizationView(
                organization.id(),
                organization.name(),
                organization.slug(),
                organization.document(),
                organization.timezone(),
                organization.status().name(),
                organization.createdAt(),
                organization.updatedAt());
    }

    private static SlaPolicyView toSlaView(SlaPolicy policy) {
        return new SlaPolicyView(
                policy.priority().name(),
                policy.responseMinutes(),
                policy.resolutionMinutes(),
                policy.updatedAt(),
                policy.updatedBy());
    }
}
