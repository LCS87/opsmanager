package com.opsmanager.organizations.presentation.controller;

import com.opsmanager.organizations.application.command.AcceptInvitationCommand;
import com.opsmanager.organizations.application.command.CreateInvitationCommand;
import com.opsmanager.organizations.application.port.in.InvitationUseCase;
import com.opsmanager.organizations.application.query.InvitationAcceptedView;
import com.opsmanager.organizations.application.query.InvitationCreatedView;
import com.opsmanager.organizations.application.query.InvitationView;
import com.opsmanager.organizations.presentation.dto.AcceptInvitationRequest;
import com.opsmanager.organizations.presentation.dto.CreateInvitationRequest;
import com.opsmanager.shared.application.security.Actor;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Convites de entrada na organização. */
@RestController
@RequestMapping("/api/v1/invitations")
@Tag(name = "Convites")
public class InvitationController {

    private final InvitationUseCase invitationUseCase;

    public InvitationController(InvitationUseCase invitationUseCase) {
        this.invitationUseCase = invitationUseCase;
    }

    @GetMapping
    @PreAuthorize("hasRole('ORG_ADMIN')")
    @Operation(summary = "Lista convites da organização, com filtro opcional por status")
    public List<InvitationView> list(
            @AuthenticationPrincipal Actor actor, @RequestParam(required = false) String status) {
        return invitationUseCase.list(actor, status);
    }

    @PostMapping
    @PreAuthorize("hasRole('ORG_ADMIN')")
    @Operation(summary = "Cria um convite e retorna o token em texto puro uma única vez")
    public ResponseEntity<InvitationCreatedView> create(
            @AuthenticationPrincipal Actor actor,
            @Valid @RequestBody CreateInvitationRequest request) {
        InvitationCreatedView created =
                invitationUseCase.create(
                        actor,
                        new CreateInvitationCommand(
                                request.email(), request.role(), request.departmentId()));
        return ResponseEntity.created(URI.create("/api/v1/invitations/" + created.id()))
                .body(created);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('ORG_ADMIN')")
    @Operation(summary = "Revoga um convite pendente")
    public void revoke(@AuthenticationPrincipal Actor actor, @PathVariable UUID id) {
        invitationUseCase.revoke(actor, id);
    }

    @PostMapping("/{token}/accept")
    @Operation(summary = "Aceite público de convite; cria usuário se o e-mail não existir")
    public InvitationAcceptedView accept(
            @PathVariable String token, @Valid @RequestBody AcceptInvitationRequest request) {
        return invitationUseCase.accept(
                new AcceptInvitationCommand(token, request.name(), request.password()));
    }
}
