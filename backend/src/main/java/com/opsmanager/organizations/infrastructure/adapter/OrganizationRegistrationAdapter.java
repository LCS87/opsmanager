package com.opsmanager.organizations.infrastructure.adapter;

import com.opsmanager.auth.application.port.out.OrganizationRegistrationPort;
import com.opsmanager.auth.application.port.out.RegisteredOrganization;
import com.opsmanager.organizations.domain.model.Membership;
import com.opsmanager.organizations.domain.model.Organization;
import com.opsmanager.organizations.domain.model.SlaPolicy;
import com.opsmanager.organizations.domain.port.MembershipRepository;
import com.opsmanager.organizations.domain.port.OrganizationRepository;
import com.opsmanager.organizations.domain.port.SlaPolicyRepository;
import com.opsmanager.shared.application.exception.BusinessRuleException;
import com.opsmanager.shared.application.port.AuditActions;
import com.opsmanager.shared.application.port.AuditEvent;
import com.opsmanager.shared.application.port.AuditPublisher;
import com.opsmanager.shared.domain.security.Role;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Registro transacional de uma nova organização: organização com slug único, membership ORG_ADMIN
 * do primeiro administrador e as 4 políticas de SLA padrão. Participa da transação do caso de uso
 * de registro (auth), garantindo tudo-ou-nada.
 */
@Component
public class OrganizationRegistrationAdapter implements OrganizationRegistrationPort {

    private final OrganizationRepository organizationRepository;
    private final MembershipRepository membershipRepository;
    private final SlaPolicyRepository slaPolicyRepository;
    private final AuditPublisher auditPublisher;
    private final Clock clock;

    public OrganizationRegistrationAdapter(
            OrganizationRepository organizationRepository,
            MembershipRepository membershipRepository,
            SlaPolicyRepository slaPolicyRepository,
            AuditPublisher auditPublisher,
            Clock clock) {
        this.organizationRepository = organizationRepository;
        this.membershipRepository = membershipRepository;
        this.slaPolicyRepository = slaPolicyRepository;
        this.auditPublisher = auditPublisher;
        this.clock = clock;
    }

    @Override
    public RegisteredOrganization register(
            String organizationName, String document, UUID adminUserId, String adminEmail) {
        Instant now = clock.instant();
        String name = organizationName == null ? "" : organizationName.trim();
        String slug = Organization.uniqueSlug(name, organizationRepository::existsBySlug);
        Organization organization;
        try {
            organization =
                    Organization.create(name, document, Organization.DEFAULT_TIMEZONE, slug, now);
        } catch (IllegalArgumentException ex) {
            throw new BusinessRuleException(ex.getMessage());
        }
        Organization saved = organizationRepository.save(organization);
        membershipRepository.save(
                Membership.create(saved.id(), adminUserId, null, Role.ORG_ADMIN, now));
        slaPolicyRepository.saveAll(SlaPolicy.defaults(saved.id(), now));

        Map<String, Object> after = new LinkedHashMap<>();
        after.put("name", saved.name());
        after.put("slug", saved.slug());
        after.put("document", saved.document());
        after.put("timezone", saved.timezone());
        auditPublisher.publish(
                AuditEvent.of(
                                saved.id(),
                                adminUserId,
                                adminEmail,
                                AuditActions.ORGANIZATION_CREATED,
                                "Organization",
                                saved.id().toString(),
                                "Organização " + saved.name() + " criada.")
                        .withStates(null, after));
        return new RegisteredOrganization(saved.id(), saved.name(), saved.slug());
    }
}
