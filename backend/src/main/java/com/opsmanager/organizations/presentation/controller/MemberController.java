package com.opsmanager.organizations.presentation.controller;

import com.opsmanager.organizations.application.command.UpdateMemberCommand;
import com.opsmanager.organizations.application.port.in.MemberUseCase;
import com.opsmanager.organizations.application.query.MemberFilter;
import com.opsmanager.organizations.application.query.MemberView;
import com.opsmanager.organizations.presentation.dto.UpdateMemberRequest;
import com.opsmanager.shared.application.PagedResult;
import com.opsmanager.shared.application.security.Actor;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Membros da organização ativa. */
@RestController
@RequestMapping("/api/v1/members")
@Tag(name = "Membros")
public class MemberController {

    private final MemberUseCase memberUseCase;

    public MemberController(MemberUseCase memberUseCase) {
        this.memberUseCase = memberUseCase;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ORG_ADMIN', 'MANAGER', 'AUDITOR')")
    @Operation(summary = "Lista membros da organização com filtros e paginação")
    public PagedResult<MemberView> list(
            @AuthenticationPrincipal Actor actor,
            @RequestParam(required = false) String role,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) UUID departmentId,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return memberUseCase.list(
                actor, new MemberFilter(role, status, departmentId, q), page, size);
    }

    @PatchMapping("/{id}")
    @PreAuthorize("hasRole('ORG_ADMIN')")
    @Operation(summary = "Altera papel, departamento ou status de um membro")
    public MemberView update(
            @AuthenticationPrincipal Actor actor,
            @PathVariable UUID id,
            @Valid @RequestBody UpdateMemberRequest request) {
        return memberUseCase.update(
                actor,
                id,
                new UpdateMemberCommand(request.role(), request.departmentId(), request.status()));
    }
}
