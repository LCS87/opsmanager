package com.opsmanager.organizations.application.query;

import java.util.UUID;

/** Resultado do aceite público de um convite. */
public record InvitationAcceptedView(
        UUID organizationId, String organizationName, String email, String role) {}
