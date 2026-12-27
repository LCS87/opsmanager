package com.opsmanager.organizations.presentation.dto;

import jakarta.validation.constraints.Pattern;
import java.util.UUID;

/** Payload de PATCH /members/{id} (campos nulos não são alterados). */
public record UpdateMemberRequest(
        @Pattern(
                        regexp = "ORG_ADMIN|MANAGER|AGENT|REQUESTER|AUDITOR",
                        message =
                                "deve ser um papel válido (ORG_ADMIN, MANAGER, AGENT, REQUESTER,"
                                        + " AUDITOR)")
                String role,
        UUID departmentId,
        @Pattern(regexp = "ACTIVE|DISABLED", message = "deve ser ACTIVE ou DISABLED")
                String status) {}
