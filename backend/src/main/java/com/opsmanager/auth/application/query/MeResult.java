package com.opsmanager.auth.application.query;

import java.util.List;

/** Contexto do usuário autenticado (/auth/me), sem tokens. */
public record MeResult(
        UserSummary user,
        OrganizationSummary activeOrganization,
        List<OrganizationSummary> organizations) {}
