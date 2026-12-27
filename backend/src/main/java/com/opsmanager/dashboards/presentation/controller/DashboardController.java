package com.opsmanager.dashboards.presentation.controller;

import com.opsmanager.dashboards.application.DashboardService;
import com.opsmanager.dashboards.domain.DashboardIndicator;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/dashboard")
@Tag(name = "Dashboards", description = "Indicadores e relatórios operacionais")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @Operation(summary = "Obter indicadores gerais do dashboard", description = "Cards com métricas pendências, SLA, MTFR, MTTR e top ativos")
    @ApiResponse(responseCode = "200", description = "Indicadores do dashboard")
    @GetMapping
    public ResponseEntity<List<DashboardIndicator>> getDashboardIndicators(@AuthenticationPrincipal UserDetails userDetails) {
        // Em produção, organizationId viria do JWT claim 'org' ou do SecurityContext
        // Para o MVP, usamos um UUID placeholder
        UUID orgId = UUID.randomUUID(); // TODO: integrar com TenantContext
        List<DashboardIndicator> indicators = Arrays.asList(
                dashboardService.getPendenciasCount(orgId),
                dashboardService.getAderenciaSlaCount(orgId),
                dashboardService.getMtfRCount(orgId),
                dashboardService.getMttrCount(orgId),
                dashboardService.getTopAtivosCount(orgId)
        );
        return ResponseEntity.ok(indicators);
    }

    @Operation(summary = "Listar ordens por status", description = "Contagem de ordens por status (OPEN, IN_PROGRESS, WAITING, RESOLVED, CLOSED, CANCELED)")
    @ApiResponse(responseCode = "200", description = "Contagem por status")
    @GetMapping("/status")
    public ResponseEntity<List<Map<String, Object>>> getOrdensPorStatus(@AuthenticationPrincipal UserDetails userDetails) {
        UUID orgId = UUID.randomPlaceholder(); // TODO: integrar com TenantContext
        List<Map<String, Object>> result = dashboardService.getOrdenesPorStatus(orgId);
        return ResponseEntity.ok(result);
    }

    @Operation(summary = "Listar ordens recentes", description = "Últimas ordens de serviço criadas com status e título")
    @ApiResponse(responseCode = "200", description = "Lista de ordens recentes")
    @GetMapping("/recentes")
    public ResponseEntity<List<Map<String, Object>>> getOrdensRecentes(@AuthenticationPrincipal UserDetails userDetails,
                                                                     @RequestParam(defaultValue = "10") int limit) {
        UUID orgId = UUID.randomPlaceholder(); // TODO: integrar com TenantContext
        List<Map<String, Object>> result = dashboardService.getOrdensRecentes(orgId, limit);
        return ResponseEntity.ok(result);
    }

    @Operation(summary = "Listar top ativos", description = "Top ativos com código, nome e criticidade")
    @ApiResponse(responseCode = "200", description = "Lista de top ativos")
    @GetMapping("/top-ativos")
    public ResponseEntity<List<Map<String, Object>>> getTopAtivos(@AuthenticationPrincipal UserDetails userDetails,
                                                                 @RequestParam(defaultValue = "5") int limit) {
        UUID orgId = UUID.randomPlaceholder(); // TODO: integrar com TenantContext
        List<Map<String, Object>> result = dashboardService.getTopAtivos(orgId, limit);
        return ResponseEntity.ok(result);
    }
}