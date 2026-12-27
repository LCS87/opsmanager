package com.opsmanager.auth.application.query;

import java.util.List;

/** Resultado de registro, login ou troca de organização: tokens + contexto do usuário. */
public record AuthResult(
        UserSummary user,
        OrganizationSummary activeOrganization,
        List<OrganizationSummary> organizations,
        String accessToken,
        String refreshToken,
        long expiresIn) {}
