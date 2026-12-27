package com.opsmanager.auth.presentation.dto;

import com.opsmanager.auth.application.query.MeResult;
import java.util.List;

/** Contexto do usuário autenticado (/auth/me). */
public record MeResponse(
        UserResponse user,
        OrganizationResponse activeOrganization,
        List<OrganizationResponse> organizations) {

    public static MeResponse from(MeResult result) {
        return new MeResponse(
                UserResponse.from(result.user()),
                OrganizationResponse.from(result.activeOrganization()),
                result.organizations().stream().map(OrganizationResponse::from).toList());
    }
}
