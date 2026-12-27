package com.opsmanager.organizations.presentation.controller;

import com.opsmanager.organizations.application.command.CreateDepartmentCommand;
import com.opsmanager.organizations.application.command.UpdateDepartmentCommand;
import com.opsmanager.organizations.application.port.in.DepartmentUseCase;
import com.opsmanager.organizations.application.query.DepartmentView;
import com.opsmanager.organizations.presentation.dto.CreateDepartmentRequest;
import com.opsmanager.organizations.presentation.dto.UpdateDepartmentRequest;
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
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Departamentos da organização ativa. */
@RestController
@RequestMapping("/api/v1/departments")
@Tag(name = "Departamentos")
public class DepartmentController {

    private final DepartmentUseCase departmentUseCase;

    public DepartmentController(DepartmentUseCase departmentUseCase) {
        this.departmentUseCase = departmentUseCase;
    }

    @GetMapping
    @Operation(summary = "Lista departamentos, com filtros opcionais por status e nome")
    public List<DepartmentView> list(
            @AuthenticationPrincipal Actor actor,
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) String q) {
        return departmentUseCase.list(actor, active, q);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ORG_ADMIN', 'MANAGER')")
    @Operation(summary = "Cria um departamento")
    public ResponseEntity<DepartmentView> create(
            @AuthenticationPrincipal Actor actor,
            @Valid @RequestBody CreateDepartmentRequest request) {
        DepartmentView created =
                departmentUseCase.create(actor, new CreateDepartmentCommand(request.name()));
        return ResponseEntity.created(URI.create("/api/v1/departments/" + created.id()))
                .body(created);
    }

    @PatchMapping("/{id}")
    @PreAuthorize("hasRole('ORG_ADMIN')")
    @Operation(summary = "Renomeia e/ou ativa/desativa um departamento")
    public DepartmentView update(
            @AuthenticationPrincipal Actor actor,
            @PathVariable UUID id,
            @Valid @RequestBody UpdateDepartmentRequest request) {
        return departmentUseCase.update(
                actor, id, new UpdateDepartmentCommand(request.name(), request.active()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('ORG_ADMIN')")
    @Operation(summary = "Desativa (soft delete) um departamento sem vínculos ativos")
    public void deactivate(@AuthenticationPrincipal Actor actor, @PathVariable UUID id) {
        departmentUseCase.deactivate(actor, id);
    }
}
