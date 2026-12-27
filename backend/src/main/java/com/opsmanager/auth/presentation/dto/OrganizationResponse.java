package com.opsmanager.auth.presentation.dto;

import com.opsmanager.auth.application.query.OrganizationSummary;
import java.util.UUID;

/** Organização disponível ao usuário e papel exercido nela. */
public record OrganizationResponse(UUID id, String name, String role) {

    public static OrganizationResponse from(OrganizationSummary summary) {
        return new OrganizationResponse(summary.id(), summary.name(), summary.role());
    }
}
