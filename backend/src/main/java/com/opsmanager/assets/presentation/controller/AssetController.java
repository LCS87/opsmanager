package com.opsmanager.assets.presentation.controller;

import com.opsmanager.assets.application.AssetService;
import com.opsmanager.assets.domain.model.Asset;
import com.opsmanager.assets.domain.vo.AssetVo;
import com.opsmanager.shared.application.exception.BusinessRuleException;
import com.opsmanager.shared.presentation.error.ProblemDetail;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/assets")
@Tag(name = "Assets", description = "Gestão de ativos e equipamentos")
public class AssetController {

    private final AssetService assetService;

    public AssetController(AssetService assetService) {
        this.assetService = assetService;
    }

    @Operation(summary = "Criar ativo", description = "Cadastra um novo ativo na organização. Código e série devem ser únicos por organização.")
    @ApiResponse(responseCode = "201", description = "Ativo criado com sucesso")
    @ApiResponse(responseCode = "400", description = "Dados inválidos")
    @ApiResponse(responseCode = "409", description = "Código ou série duplicados na organização")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ResponseEntity<AssetVo> create(@Valid @RequestBody AssetCreateRequest request,
                                          @AuthenticationPrincipal UserDetails userDetails) {
        UUID orgId = extractOrganizationId(userDetails);
        Asset asset = new Asset();
        asset.setCode(request.code());
        asset.setName(request.name());
        asset.setType(request.type());
        asset.setCriticality(request.criticality());
        asset.setSerialNumber(request.serialNumber());
        asset.setLocation(request.location());
        asset.setNotes(request.notes());
        asset.setDepartmentId(request.departmentId());
        asset.setCustodianId(request.custodianId());
        asset.setOrganizationId(orgId);

        Asset created = assetService.create(asset, orgId, null);
        AssetVo vo = toVo(created);
        return ResponseEntity.status(HttpStatus.CREATED).body(vo);
    }

    @Operation(summary = "Atualizar ativo", description = "Atualiza dados de um ativo existente. Código e série devem permanecer únicos na organização.")
    @ApiResponse(responseCode = "200", description = "Ativo atualizado")
    @ApiResponse(responseCode = "400", description = "Dados inválidos")
    @ApiResponse(responseCode = "404", description = "Ativo não encontrado")
    @ApiResponse(responseCode = "409", description = "Código ou série duplicados")
    @PatchMapping("/{id}")
    public ResponseEntity<AssetVo> update(@PathVariable Long id,
                                          @Valid @RequestBody AssetUpdateRequest request,
                                          @AuthenticationPrincipal UserDetails userDetails) {
        UUID orgId = extractOrganizationId(userDetails);
        try {
            assetService.update(id, toAsset(id, request, orgId), orgId);
        } catch (BusinessRuleException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ProblemDetail.problema(HttpStatus.CONFLICT, e.getMessage()));
        }
        Asset atualizado = assetService.findById(id).orElseThrow();
        return ResponseEntity.ok(toVo(atualizado));
    }

    @Operation(summary = "Consultar ativo por ID", description = "Retorna os detalhes de um ativo específico.")
    @ApiResponse(responseCode = "200", description = "Ativo encontrado")
    @ApiResponse(responseCode = "404", description = "Ativo não encontrado ou de outra organização")
    @GetMapping("/{id}")
    public ResponseEntity<AssetVo> getById(@PathVariable Long id,
                                           @AuthenticationPrincipal UserDetails userDetails) {
        UUID orgId = extractOrganizationId(userDetails);
        return assetService.findById(id)
                .filter(a -> a.getOrganizationId().equals(orgId))
                .map(a -> ResponseEntity.ok(toVo(a)))
                .orElse(ResponseEntity.notFound().build());
    }

    @Operation(summary = "Remover/baixar ativo", description = "Altera o status para RETIRED (definitivo) ou INACTIVE. Bloqueado se houver OS em OPEN/IN_PROGRESS/WAITING.")
    @ApiResponse(responseCode = "200", description = "Status atualizado")
    @ApiResponse(responseCode = "400", description = "Não possível: Ordens de serviço vinculadas abertas")
    @ApiResponse(responseCode = "404", description = "Ativo não encontrado")
    @PostMapping("/{id}/status")
    public ResponseEntity<AssetVo> setStatus(@PathVariable Long id,
                                             @RequestParam String status,
                                             @AuthenticationPrincipal UserDetails userDetails) {
        UUID orgId = extractOrganizationId(userDetails);
        try {
            assetService.setStatus(id, status, orgId);
        } catch (BusinessRuleException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ProblemDetail.problema(HttpStatus.BAD_REQUEST, e.getMessage()));
        }
        Asset atualizado = assetService.findById(id).orElseThrow();
        return ResponseEntity.ok(toVo(atualizado));
    }

    @Operation(summary = "Listar ativos", description = "Lista ativos da organização com filtros opicionais (status, busca textual).")
    @ApiResponse(responseCode = "200", description = "Lista de ativos")
    @GetMapping
    public ResponseEntity<List<AssetVo>> list(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String q,
            @AuthenticationPrincipal UserDetails userDetails) {
        UUID orgId = extractOrganizationId(userDetails);
        List<Asset> assets = assetService.listByOrganization(orgId, status, q, null, null);
        List<AssetVo> ves = assets.stream().map(this::toVo).collect(java.util.stream.Collectors.toList());
        return ResponseEntity.ok(ves);
    }

    @Operation(summary = "Contar ativos", description = "Conta ativos da organização com filtros opcionais.")
    @ApiResponse(responseCode = "200", description = "Contagem total")
    @GetMapping("/count")
    public ResponseEntity<Long> count(
            @RequestParam(required = false) String status,
            @AuthenticationPrincipal UserDetails userDetails) {
        UUID orgId = extractOrganizationId(userDetails);
        long total = assetService.countByOrganization(orgId, status);
        return ResponseEntity.ok(total);
    }

    private UUID extractOrganizationId(UserDetails userDetails) {
        // Em produção, o organizationId viria do JWT claim 'org' ou do SecurityContext
        // Para o MVP, extraímos do nome do usuário ou usamos um valor fixo de teste
        // TODO: integrar com TenantContext / JWT claim
        return UUID.randomUUID(); // placeholder - será substituído pelo filtro JWT
    }

    private static Asset toAsset(Long id, AssetUpdateRequest request, UUID orgId) {
        Asset a = new Asset();
        a.setId(id);
        a.setCode(request.code());
        a.setName(request.name());
        a.setType(request.type());
        a.setCriticality(request.criticality());
        a.setSerialNumber(request.serialNumber());
        a.setLocation(request.location());
        a.setNotes(request.notes());
        a.setDepartmentId(request.departmentId());
        a.setCustodianId(request.custodianId());
        a.setOrganizationId(orgId);
        return a;
    }

    private AssetVo toVo(Asset a) {
        return new AssetVo(
                a.getId(),
                a.getCode(),
                a.getName(),
                a.getType(),
                a.getCriticality(),
                a.getStatus(),
                a.getSerialNumber(),
                a.getLocation(),
                a.getAcquiredOn(),
                a.getWarrantyUntil(),
                a.getNotes(),
                a.getOrganizationId(),
                a.getDepartmentId(),
                a.getCustodianId(),
                a.getCreatedBy(),
                a.getUpdatedAt(),
                a.getVersion()
        );
    }

    // Request DTOs internos (ou poderiam ser em package separado)
    public record AssetCreateRequest(
            String code,
            String name,
            String type,
            String criticality,
            String serialNumber,
            String location,
            String notes,
            UUID departmentId,
            UUID custodianId
    ) {}

    public record AssetUpdateRequest(
            String code,
            String name,
            String type,
            String criticality,
            String serialNumber,
            String location,
            String notes,
            UUID departmentId,
            UUID custodianId
    ) {}
}