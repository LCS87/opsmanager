package com.opsmanager.organizations.presentation.controller;

import com.opsmanager.organizations.application.command.UpdateOrganizationCommand;
import com.opsmanager.organizations.application.command.UpdateSlaPolicyCommand;
import com.opsmanager.organizations.application.port.in.OrganizationUseCase;
import com.opsmanager.organizations.application.query.OrganizationView;
import com.opsmanager.organizations.application.query.SlaPolicyView;
import com.opsmanager.organizations.presentation.dto.UpdateOrganizationRequest;
import com.opsmanager.organizations.presentation.dto.UpdateSlaPolicyRequest;
import com.opsmanager.shared.application.security.Actor;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Configurações da organização ativa e políticas de SLA. */
@RestController
@RequestMapping("/api/v1/organization")
@Tag(name = "Organização")
public class OrganizationController {

    private final OrganizationUseCase organizationUseCase;

    public OrganizationController(OrganizationUseCase organizationUseCase) {
        this.organizationUseCase = organizationUseCase;
    }

    @GetMapping
    @Operation(summary = "Dados da organização ativa")
    public OrganizationView get(@AuthenticationPrincipal Actor actor) {
        return organizationUseCase.get(actor);
    }

    @PatchMapping
    @PreAuthorize("hasAuthority('org:settings:write')")
    @Operation(summary = "Atualiza nome, documento e fuso horário da organização")
    public OrganizationView update(
            @AuthenticationPrincipal Actor actor,
            @Valid @RequestBody UpdateOrganizationRequest request) {
        return organizationUseCase.update(
                actor,
                new UpdateOrganizationCommand(
                        request.name(), request.document(), request.timezone()));
    }

    @GetMapping("/sla-policies")
    @Operation(summary = "Lista as políticas de SLA por prioridade")
    public List<SlaPolicyView> listSlaPolicies(@AuthenticationPrincipal Actor actor) {
        return organizationUseCase.listSlaPolicies(actor);
    }

    @PutMapping("/sla-policies/{priority}")
    @PreAuthorize("hasAnyRole('ORG_ADMIN', 'MANAGER')")
    @Operation(summary = "Atualiza os tempos-alvo de uma política de SLA")
    public SlaPolicyView updateSlaPolicy(
            @AuthenticationPrincipal Actor actor,
            @PathVariable String priority,
            @Valid @RequestBody UpdateSlaPolicyRequest request) {
        return organizationUseCase.updateSlaPolicy(
                actor,
                priority,
                new UpdateSlaPolicyCommand(request.responseMinutes(), request.resolutionMinutes()));
    }
}
