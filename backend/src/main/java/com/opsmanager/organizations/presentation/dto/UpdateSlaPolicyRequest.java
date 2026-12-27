package com.opsmanager.organizations.presentation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Payload de PUT /organization/sla-policies/{priority}. */
public record UpdateSlaPolicyRequest(
        @NotNull(message = "é obrigatório")
                @Min(value = 1, message = "deve ser maior que zero")
                @Schema(description = "Tempo-alvo de primeira resposta em minutos", example = "20")
                Integer responseMinutes,
        @NotNull(message = "é obrigatório")
                @Min(value = 1, message = "deve ser maior que zero")
                @Schema(description = "Tempo-alvo de resolução em minutos", example = "300")
                Integer resolutionMinutes) {}
