package com.opsmanager.audit.presentation.controller;

import com.opsmanager.audit.application.port.in.AuditQueryUseCase;
import com.opsmanager.audit.application.query.AuditLogDetailView;
import com.opsmanager.audit.application.query.AuditLogSummaryView;
import com.opsmanager.audit.application.query.SearchAuditLogsQuery;
import com.opsmanager.shared.application.PagedResult;
import com.opsmanager.shared.application.security.Actor;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Instant;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Consulta da trilha de auditoria da organização ativa (ADMIN e AUDITOR). */
@RestController
@RequestMapping("/api/v1/audit-logs")
@Tag(name = "Auditoria")
public class AuditLogController {

    private final AuditQueryUseCase auditQueryUseCase;

    public AuditLogController(AuditQueryUseCase auditQueryUseCase) {
        this.auditQueryUseCase = auditQueryUseCase;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ORG_ADMIN', 'AUDITOR')")
    @Operation(summary = "Consulta paginada de auditoria (mais recentes primeiro)")
    public PagedResult<AuditLogSummaryView> search(
            @AuthenticationPrincipal Actor actor,
            @RequestParam(required = false) UUID actorId,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String entityType,
            @RequestParam(required = false) String entityId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
                    Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
                    Instant to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return auditQueryUseCase.search(
                actor,
                new SearchAuditLogsQuery(
                        actorId, action, entityType, entityId, from, to, page, size));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ORG_ADMIN', 'AUDITOR')")
    @Operation(summary = "Detalhe de um registro de auditoria com beforeState e afterState")
    public AuditLogDetailView get(@AuthenticationPrincipal Actor actor, @PathVariable long id) {
        return auditQueryUseCase.get(actor, id);
    }
}
