package com.opsmanager.serviceorders.presentation.controller;

import com.opsmanager.serviceorders.application.ServiceOrderService;
import com.opsmanager.serviceorders.domain.model.ServiceOrder;
import com.opsmanager.serviceorders.domain.model.OrderStatus;
import com.opsmanager.serviceorders.domain.model.OrderType;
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
@RequestMapping("/api/v1/service-orders")
@Tag(name = "ServiceOrders", description = "Gestão de ordens de serviço e solicitações")
public class ServiceOrderController {

    private final ServiceOrderService serviceOrderService;

    public ServiceOrderController(ServiceOrderService serviceOrderService) {
        this.serviceOrderService = serviceOrderService;
    }

    @Operation(summary = "Criar ordem de serviço/solicitação", description = "Abre uma nova OS. Somente solicitantes (REQUEST) podem abrir solicitações; gestão pode abrir qualquer tipo.")
    @ApiResponse(responseCode = "201", description = "OS criada com sucesso")
    @ApiResponse(responseCode = "400", description = "Dados inválidos")
    @ApiResponse(responseCode = "409", description = "Número de OS duplicado")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ResponseEntity<ServiceOrder> create(@Valid @RequestBody ServiceOrderCreateRequest request,
                                               @AuthenticationPrincipal UserDetails userDetails) {
        // Extrair organizationId do JWT/SecurityContext - placeholder
        UUID orgId = UUID.randomUUID(); // TODO: integrar com TenantContext

        ServiceOrder order = new ServiceOrder();
        order.setTitle(request.title());
        order.setDescription(request.description());
        order.setOrigin(request.origin() != null ? request.origin() : OrderType.REQUEST);
        order.setPriority(request.priority());
        order.setCriticality(request.criticality());
        order.setRequesterId(request.requesterId());
        order.setRequesterName(request.requesterName());
        order.setRequesterEmail(request.requesterEmail());

        ServiceOrder created = serviceOrderService.create(order, orgId, null);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @Operation(summary = "Transitar ordem de serviço", description = "Altera o status da OS (START, WAIT, RESOLVE, CLOSE, CANCEL). Regras de propriedade por papel.")
    @ApiResponse(responseCode = "200", description = "Status atualizado")
    @ApiResponse(responseCode = "400", description = "Transição inválida ou regras de propriedade violadas")
    @ApiResponse(responseCode = "404", description = "OS não encontrada")
    @PatchMapping("/{id}/status")
    public ResponseEntity<ServiceOrder> transitionStatus(@PathVariable Long id,
                                                         @RequestParam OrderStatus status,
                                                         @RequestParam String role,
                                                         @AuthenticationPrincipal UserDetails userDetails) {
        try {
            ServiceOrder updated = serviceOrderService.transitionTo(id, status, role, UUID.randomUUID(), "Transição via API");
            return ResponseEntity.ok(updated);
        } catch (BusinessRuleException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ProblemDetail.problema(HttpStatus.BAD_REQUEST, e.getMessage()));
        }
    }

    @Operation(summary = "Atribuir responsável à OS", description = "Atribui um agente à ordem de serviço.")
    @ApiResponse(responseCode = "200", description = "Responsável atribuído")
    @ApiResponse(responseCode = "400", description = "Não é possível atribuir neste estado/role")
    @ApiResponse(responseCode = "404", description = "OS não encontrada")
    @PatchMapping("/{id}/assignee")
    public ResponseEntity<ServiceOrder> assignAssignee(@PathVariable Long id,
                                                       @RequestParam UUID assigneeId,
                                                       @RequestParam String role,
                                                       @AuthenticationPrincipal UserDetails userDetails) {
        try {
            ServiceOrder updated = serviceOrderService.assignAssignee(id, assigneeId, role, UUID.randomUUID());
            return ResponseEntity.ok(updated);
        } catch (BusinessRuleException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ProblemDetail.problema(HttpStatus.BAD_REQUEST, e.getMessage()));
        }
    }

    @Operation(summary = "Adicionar comentário à OS", description = "Adiciona um comentário público ou interno à ordem de serviço.")
    @ApiResponse(responseCode = "200", description = "Comentário adicionado")
    @ApiResponse(responseCode = "400", description = "Tipo de comentário inválido para este tipo de OS")
    @ApiResponse(responseCode = "404", description = "OS não encontrada")
    @PostMapping("/{id}/comments")
    public ResponseEntity<ServiceOrder> addComment(@PathVariable Long id,
                                                   @RequestParam String type,
                                                   @RequestParam String text,
                                                   @AuthenticationPrincipal UserDetails userDetails) {
        try {
            ServiceOrder updated = serviceOrderService.addComment(id, UUID.randomUUID(), " usuário ", type, text);
            return ResponseEntity.ok(updated);
        } catch (BusinessRuleException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ProblemDetail.problema(HttpStatus.BAD_REQUEST, e.getMessage()));
        }
    }

    @Operation(summary = "Listar ordens de serviço", description = "Lista OS com filtros opicionais (status, título, solicitante).")
    @ApiResponse(responseCode = "200", description = "Lista de ordens")
    @GetMapping
    public ResponseEntity<List<ServiceOrderListItem>> list(
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(required = false) String title,
            @AuthenticationPrincipal UserDetails userDetails) {
        List<ServiceOrder> orders = serviceOrderService.listByStatus(status, null, null);
        List<ServiceOrderListItem> items = orders.stream().map(o -> new ServiceOrderListItem(
                o.getId(),
                o.getOrderNumber(),
                o.getTitle(),
                o.getStatus(),
                o.getCreatedAt()
        )).collect(java.util.stream.Collectors.toList());
        return ResponseEntity.ok(items);
    }

    @Operation(summary = "Contar ordens por status", description = "Conta ordens pelo status informado.")
    @ApiResponse(responseCode = "200", description = "Contagem total")
    @GetMapping("/count")
    public ResponseEntity<Long> count(@RequestParam(required = false) OrderStatus status) {
        long total = serviceOrderService.countByStatus(status);
        return ResponseEntity.ok(total);
    }

    @Operation(summary = "Listar ordens do solicitante", description = "Lista todas as OS abertas por um solicitante específico.")
    @ApiResponse(responseCode = "200", description = "Lista de ordens")
    @GetMapping("/my-orders")
    public ResponseEntity<List<ServiceOrderListItem>> myOrders(@AuthenticationPrincipal UserDetails userDetails) {
        // Extrair requesterId do usuário autenticado
        UUID requesterId = UUID.randomUUID(); // TODO: integrar com SecurityContext
        List<ServiceOrder> orders = serviceOrderService.listByRequester(requesterId);
        List<ServiceOrderListItem> items = orders.stream().map(o -> new ServiceOrderListItem(
                o.getId(),
                o.getOrderNumber(),
                o.getTitle(),
                o.getStatus(),
                o.getCreatedAt()
        )).collect(java.util.stream.Collectors.toList());
        return ResponseEntity.ok(items);
    }

    // DTOs internos

    public record ServiceOrderCreateRequest(
            String title,
            String description,
            OrderType origin,
            String priority,
            String criticality,
            UUID requesterId,
            String requesterName,
            String requesterEmail
    ) {}

    public record ServiceOrderListItem(
            Long id,
            String orderNumber,
            String title,
            OrderStatus status,
            LocalDateTime createdAt
    ) {}
}